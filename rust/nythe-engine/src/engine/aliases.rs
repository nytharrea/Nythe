use super::*;

impl NytheEngine {
    pub(super) async fn handle_refresh_defaults(&self) {
        let Some(client) = self.active_client() else {
            return;
        };
        if let Ok(defaults) = client.get_defaults().await {
            let _ = self.vault.save_defaults(&defaults);
            self.mutate_and_notify(|c| {
                c.snapshot.defaults = defaults_to_snapshot(&defaults);
            });
        }
    }

    pub(super) async fn handle_refresh_aliases(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_aliases") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.mutate_and_notify(|c| {
            c.snapshot.is_refreshing = true;
            c.snapshot.error_banner = None;
        });
        let result = client.get_all_aliases().await;
        match result {
            Ok(aliases) => {
                let aliases_for_db = aliases.clone();
                let vault_for_db = Arc::clone(&self.vault);
                let _ = tokio::task::spawn_blocking(move || {
                    let _ = vault_for_db.replace_aliases(&aliases_for_db);
                })
                .await;
                let has_alerts_or_baseline = self
                    .vault
                    .load_alert_prefs()
                    .map(|p| p.enabled)
                    .unwrap_or(false)
                    || self.vault.load_activity_baseline().ok().flatten().is_some();
                if has_alerts_or_baseline {
                    let next_baseline = build_activity_baseline(&aliases);
                    let _ = self.vault.save_activity_baseline(&next_baseline);
                }
                self.mutate_and_notify(|c| {
                    c.all_aliases = aliases;
                    c.snapshot.is_refreshing = false;
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                    recompute_alias_contacts(c);
                    recompute_stats(c);
                    recompute_hygiene_audit(c);
                });
            }
            Err(MailxApiError::Unauthenticated) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.is_refreshing = false;
                });
                self.handle_session_expired();
                self.set_error(
                    "Session expired; please sign in again (local contacts & labels preserved)"
                        .into(),
                );
            }
            Err(e) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.is_refreshing = false;
                });
                self.push_snack(e.to_string(), true);
            }
        }
    }

    /// Fast single-alias refresh (`GET /v1/alias/:id`) for Alias Detail screen.
    pub(super) async fn handle_refresh_alias(&self, alias_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("refresh_alias:{alias_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        match client.get_alias(alias_id).await {
            Ok(fresh) => {
                self.mutate_and_notify(|c| {
                    if let Some(slot) = c.all_aliases.iter_mut().find(|a| a.id == fresh.id) {
                        *slot = fresh;
                    } else {
                        c.all_aliases.push(fresh);
                    }
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                    recompute_alias_contacts(c);
                    recompute_stats(c);
                    recompute_hygiene_audit(c);
                });
                self.persist_aliases_snapshot();
            }
            Err(MailxApiError::Unauthenticated) => {
                self.handle_session_expired();
            }
            Err(_) => {}
        }
    }

    pub(super) async fn handle_create_alias(&self, draft: CreateAliasDraft) {
        let _permit = match self.single_flight.try_acquire("create_alias") {
            Some(p) => p,
            None => return,
        };
        if let Err(e) = validate_create_alias_draft(&draft) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.create_alias(&draft).await;
        self.set_busy(false);

        match res {
            Ok(created) => {
                let created_email = created.name.clone();
                self.mutate_and_notify(|c| {
                    c.all_aliases.insert(0, created);
                    c.snapshot.last_created_alias_email = Some(created_email.clone());
                    recompute_visible_aliases(c);
                    recompute_stats(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack(format!("Created {created_email}"), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_edit_alias(
        &self,
        alias_id: &str,
        description: &str,
        enabled: bool,
        recipients: &str,
        from_name: &str,
    ) {
        let _permit = match self.single_flight.try_acquire(format!("edit:{alias_id}")) {
            Some(p) => p,
            None => return,
        };
        if let Err(e) = validate_from_name(from_name) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let clean_rcps = recipients.trim();
        if clean_rcps.is_empty() {
            self.push_snack("Select at least one verified recipient".into(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        let clean_desc = description.trim();
        let clean_from = from_name.trim();

        self.set_busy(true);
        let res = client
            .update_alias(alias_id, clean_desc, enabled, clean_rcps, clean_from)
            .await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                        a.description = clean_desc.to_string();
                        a.enabled = enabled;
                        a.recipients = clean_rcps.to_string();
                        a.from_name = clean_from.to_string();
                    }
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack("Alias updated".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_toggle_enabled(&self, alias_id: &str) {
        let _permit = match self.single_flight.try_acquire(format!("enable:{alias_id}")) {
            Some(p) => p,
            None => return,
        };
        let (client, target) = match self.core.read() {
            Ok(c) => (
                c.client.clone(),
                c.all_aliases.iter().find(|a| a.id == alias_id).cloned(),
            ),
            Err(_) => return,
        };
        let (Some(client), Some(orig)) = (client, target) else {
            return;
        };
        let next_enabled = !orig.enabled;
        self.mutate_and_notify(|c| {
            if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                a.enabled = next_enabled;
            }
            recompute_visible_aliases(c);
            recompute_selected_alias(c);
        });

        let res = client
            .update_alias(
                &orig.id,
                &orig.description,
                next_enabled,
                &orig.recipients,
                &orig.from_name,
            )
            .await;

        match res {
            Ok(()) => {
                self.persist_aliases_snapshot();
                self.push_snack(
                    if next_enabled {
                        "Alias enabled".into()
                    } else {
                        "Alias disabled".into()
                    },
                    false,
                );
            }
            Err(e) => {
                self.mutate_and_notify(|c| {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                        a.enabled = orig.enabled;
                    }
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                });
                self.push_snack(e.to_string(), true);
            }
        }
    }

    pub(super) async fn handle_toggle_pinned(&self, alias_id: &str) {
        let _permit = match self.single_flight.try_acquire(format!("pin:{alias_id}")) {
            Some(p) => p,
            None => return,
        };
        let (client, orig_pinned) = match self.core.read() {
            Ok(c) => (
                c.client.clone(),
                c.all_aliases
                    .iter()
                    .find(|a| a.id == alias_id)
                    .map(|a| a.pinned),
            ),
            Err(_) => return,
        };
        let (Some(client), Some(was_pinned)) = (client, orig_pinned) else {
            return;
        };
        let next_pinned = !was_pinned;
        self.mutate_and_notify(|c| {
            if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                a.pinned = next_pinned;
            }
            recompute_visible_aliases(c);
            recompute_selected_alias(c);
        });

        match client.update_alias_pinned(alias_id, next_pinned).await {
            Ok(()) => {
                self.persist_aliases_snapshot();
                self.push_snack(
                    if next_pinned {
                        "Alias pinned".into()
                    } else {
                        "Alias unpinned".into()
                    },
                    false,
                );
            }
            Err(e) => {
                self.mutate_and_notify(|c| {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                        a.pinned = was_pinned;
                    }
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                });
                self.push_snack(e.to_string(), true);
            }
        }
    }

    pub(super) async fn handle_pause_alias(&self, alias_id: &str, value: u32, unit: PauseUnit) {
        let _permit = match self.single_flight.try_acquire(format!("pause:{alias_id}")) {
            Some(p) => p,
            None => return,
        };
        let req = AliasPauseReq { value, unit };
        if let Err(e) = validate_pause_request(&req) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.pause_alias(alias_id, &req).await;
        self.set_busy(false);

        match res {
            Ok(pause_res) => {
                let parsed_until = DateTime::parse_from_rfc3339(&pause_res.paused_until)
                    .map(|dt| dt.with_timezone(&Utc))
                    .ok()
                    .or_else(|| Some(compute_fallback_pause_until(value, unit)));
                self.mutate_and_notify(|c| {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                        a.paused_until = parsed_until;
                    }
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack("Alias forwarding paused".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_unpause_alias(&self, alias_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("unpause:{alias_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.unpause_alias(alias_id).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                        a.paused_until = None;
                    }
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack("Alias resumed".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_delete_alias(&self, alias_id: &str) {
        let _permit = match self.single_flight.try_acquire(format!("delete:{alias_id}")) {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.delete_alias(alias_id).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                let now = Utc::now();
                self.mutate_and_notify(|c| {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                        a.deleted_at = Some(now);
                        a.enabled = false;
                        a.pinned = false;
                    }
                    c.snapshot.selected_alias_id = None;
                    c.snapshot.selected_alias = None;
                    recompute_visible_aliases(c);
                    recompute_stats(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack("Alias moved to Trash".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_restore_alias(&self, alias_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("restore:{alias_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.restore_alias(alias_id).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| a.id == alias_id) {
                        a.deleted_at = None;
                    }
                    recompute_visible_aliases(c);
                    recompute_selected_alias(c);
                    recompute_stats(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack("Alias restored from Trash".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_forget_alias(&self, alias_id: &str) {
        let _permit = match self.single_flight.try_acquire(format!("forget:{alias_id}")) {
            Some(p) => p,
            None => return,
        };
        let eligible = self
            .core
            .read()
            .ok()
            .and_then(|c| c.all_aliases.iter().find(|a| a.id == alias_id).cloned())
            .is_some_and(|a| a.can_forget_permanently());
        if !eligible {
            self.push_snack(
                "Only deleted custom-domain aliases can be permanently forgotten".into(),
                true,
            );
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.forget_alias(alias_id).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.all_aliases.retain(|a| a.id != alias_id);
                    c.all_alias_contacts.retain(|ct| ct.alias_id != alias_id);
                    c.snapshot.selected_alias_id = None;
                    c.snapshot.selected_alias = None;
                    recompute_visible_aliases(c);
                    recompute_alias_contacts(c);
                    recompute_stats(c);
                });
                self.persist_aliases_snapshot();
                self.persist_alias_contacts_snapshot();
                self.push_snack("Alias permanently forgotten".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_bulk_enable(&self, enabled: bool) {
        let _permit = match self.single_flight.try_acquire("bulk_enable") {
            Some(p) => p,
            None => return,
        };
        let (client, ids) = self.client_and_bulk_ids();
        let Some(client) = client else { return };
        if ids.is_empty() {
            return;
        }
        self.set_busy(true);
        let res = client.bulk_set_enabled(&ids, enabled).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                let count = ids.len();
                self.mutate_and_notify(|c| {
                    for a in &mut c.all_aliases {
                        if ids.contains(&a.id) {
                            a.enabled = enabled;
                        }
                    }
                    c.snapshot.selected_bulk_ids.clear();
                    recompute_visible_aliases(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack(
                    format!(
                        "{} {count} alias{}",
                        if enabled { "Enabled" } else { "Disabled" },
                        if count == 1 { "" } else { "es" }
                    ),
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_bulk_pin(&self, pinned: bool) {
        let _permit = match self.single_flight.try_acquire("bulk_pin") {
            Some(p) => p,
            None => return,
        };
        let (client, ids) = self.client_and_bulk_ids();
        let Some(client) = client else { return };
        if ids.is_empty() {
            return;
        }
        self.set_busy(true);
        let res = client.bulk_set_pinned(&ids, pinned).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                let count = ids.len();
                self.mutate_and_notify(|c| {
                    for a in &mut c.all_aliases {
                        if ids.contains(&a.id) {
                            a.pinned = pinned;
                        }
                    }
                    c.snapshot.selected_bulk_ids.clear();
                    recompute_visible_aliases(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack(
                    format!(
                        "{} {count} alias{}",
                        if pinned { "Pinned" } else { "Unpinned" },
                        if count == 1 { "" } else { "es" }
                    ),
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_bulk_delete(&self) {
        let _permit = match self.single_flight.try_acquire("bulk_delete") {
            Some(p) => p,
            None => return,
        };
        let (client, ids) = self.client_and_bulk_ids();
        let Some(client) = client else { return };
        if ids.is_empty() {
            return;
        }
        self.set_busy(true);
        let res = client.bulk_delete(&ids).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                let count = ids.len();
                let now = Utc::now();
                self.mutate_and_notify(|c| {
                    for a in &mut c.all_aliases {
                        if ids.contains(&a.id) {
                            a.deleted_at = Some(now);
                            a.enabled = false;
                            a.pinned = false;
                        }
                    }
                    c.snapshot.selected_bulk_ids.clear();
                    recompute_visible_aliases(c);
                    recompute_stats(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack(
                    format!(
                        "Moved {count} alias{} to Trash",
                        if count == 1 { "" } else { "es" }
                    ),
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_bulk_restore(&self) {
        let _permit = match self.single_flight.try_acquire("bulk_restore") {
            Some(p) => p,
            None => return,
        };
        let (client, ids) = self.client_and_bulk_ids();
        let Some(client) = client else { return };
        if ids.is_empty() {
            return;
        }
        self.set_busy(true);
        let res = client.bulk_restore(&ids).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                let count = ids.len();
                self.mutate_and_notify(|c| {
                    for a in &mut c.all_aliases {
                        if ids.contains(&a.id) {
                            a.deleted_at = None;
                        }
                    }
                    c.snapshot.selected_bulk_ids.clear();
                    recompute_visible_aliases(c);
                    recompute_stats(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack(
                    format!(
                        "Restored {count} alias{}",
                        if count == 1 { "" } else { "es" }
                    ),
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_bulk_forget(&self) {
        let _permit = match self.single_flight.try_acquire("bulk_forget") {
            Some(p) => p,
            None => return,
        };
        let (client, eligible_ids) = match self.core.read() {
            Ok(c) => {
                let ids: Vec<String> = c
                    .snapshot
                    .selected_bulk_ids
                    .iter()
                    .filter(|id| {
                        c.all_aliases
                            .iter()
                            .find(|a| &a.id == *id)
                            .is_some_and(Alias::can_forget_permanently)
                    })
                    .cloned()
                    .collect();
                (c.client.clone(), ids)
            }
            Err(_) => return,
        };
        let Some(client) = client else { return };
        if eligible_ids.is_empty() {
            self.push_snack(
                "No selected aliases qualify (only deleted custom-domain aliases can be forgotten)"
                    .into(),
                true,
            );
            return;
        }
        self.set_busy(true);
        let res = client.bulk_forget(&eligible_ids).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                let count = eligible_ids.len();
                self.mutate_and_notify(|c| {
                    c.all_aliases.retain(|a| !eligible_ids.contains(&a.id));
                    c.snapshot.selected_bulk_ids.clear();
                    recompute_visible_aliases(c);
                    recompute_stats(c);
                });
                self.persist_aliases_snapshot();
                self.push_snack(
                    format!(
                        "Permanently forgot {count} alias{}",
                        if count == 1 { "" } else { "es" }
                    ),
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    /// Client-side bounded-concurrency (`<= 3`) bulk pause over `PUT /v1/alias/:id/pause`.
    pub(super) async fn handle_bulk_pause(&self, value: u32, unit: PauseUnit) {
        let _permit = match self.single_flight.try_acquire("bulk_pause") {
            Some(p) => p,
            None => return,
        };
        let req = AliasPauseReq { value, unit };
        if let Err(e) = validate_pause_request(&req) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let (client, ids) = self.client_and_bulk_ids();
        let Some(client) = client else { return };
        if ids.is_empty() {
            return;
        }
        if client.current_scope() != SessionScope::FullWeb {
            self.push_snack("Bulk pause requires a Full Session login".into(), true);
            return;
        }

        self.set_busy(true);
        let semaphore = Arc::new(Semaphore::new(BULK_PAUSE_MAX_CONCURRENCY));
        let mut tasks = JoinSet::new();
        for id in ids.clone() {
            let client = Arc::clone(&client);
            let sem = Arc::clone(&semaphore);
            let req = req.clone();
            tasks.spawn(async move {
                let _guard = sem.acquire_owned().await.ok()?;
                let res = client.pause_alias(&id, &req).await;
                Some((id, res))
            });
        }

        let mut succeeded: Vec<(String, DateTime<Utc>)> = Vec::new();
        let mut failed = 0usize;
        while let Some(joined) = tasks.join_next().await {
            match joined {
                Ok(Some((id, Ok(pause_res)))) => {
                    let until = DateTime::parse_from_rfc3339(&pause_res.paused_until)
                        .map(|dt| dt.with_timezone(&Utc))
                        .unwrap_or_else(|_| compute_fallback_pause_until(value, unit));
                    succeeded.push((id, until));
                }
                _ => failed += 1,
            }
        }
        self.set_busy(false);

        let ok_count = succeeded.len();
        if ok_count > 0 {
            self.mutate_and_notify(|c| {
                for (id, until) in &succeeded {
                    if let Some(a) = c.all_aliases.iter_mut().find(|a| &a.id == id) {
                        a.paused_until = Some(*until);
                    }
                }
                c.snapshot.selected_bulk_ids.clear();
                recompute_visible_aliases(c);
                recompute_selected_alias(c);
            });
            self.persist_aliases_snapshot();
        }
        if failed == 0 {
            self.push_snack(
                format!(
                    "Paused {ok_count} alias{}",
                    if ok_count == 1 { "" } else { "es" }
                ),
                false,
            );
        } else {
            self.push_snack(
                format!(
                    "Paused {ok_count} of {} aliases ({failed} failed)",
                    ids.len()
                ),
                ok_count == 0,
            );
        }
    }

    pub(super) async fn handle_fetch_wildcard_domain_info(&self, domain: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("wildcard_info:{domain}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        match client.get_wildcard_domain_info(domain).await {
            Ok(info) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.wildcard_domain_info = Some(WildcardDomainInfoSnapshot {
                        domain: domain.trim().to_string(),
                        count: info.count,
                        limit: info.limit,
                        delimiters_used: info.delimiters_used,
                    });
                });
            }
            Err(_) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.wildcard_domain_info = None;
                });
            }
        }
    }

    pub(super) fn handle_save_alias_contact(
        &self,
        alias_id: &str,
        raw_target: &str,
        raw_name: &str,
    ) {
        let clean_alias_id = alias_id.trim();
        if clean_alias_id.is_empty() {
            return;
        }
        let clean_target = match validate_email_basic(raw_target) {
            Ok(email) => email,
            Err(e) => {
                self.push_snack(e.to_string(), true);
                return;
            }
        };
        let clean_name: String = raw_name.trim().chars().take(64).collect();
        let now_iso = Utc::now().to_rfc3339();
        let target_lower = clean_target.to_ascii_lowercase();

        self.mutate_and_notify(|c| {
            if let Some(existing) = c.all_alias_contacts.iter_mut().find(|ct| {
                ct.alias_id == clean_alias_id && ct.target_email.eq_ignore_ascii_case(&target_lower)
            }) {
                existing.target_email = clean_target;
                if !clean_name.is_empty() {
                    existing.display_name = clean_name;
                }
                existing.last_used_iso = now_iso;
            } else {
                let seq = self.snack_seq.fetch_add(1, Ordering::Relaxed);
                c.all_alias_contacts.push(AliasContact {
                    id: format!("ct-{}-{seq}", Utc::now().timestamp_millis()),
                    alias_id: clean_alias_id.to_string(),
                    target_email: clean_target,
                    display_name: clean_name,
                    last_used_iso: now_iso,
                });
            }
            recompute_alias_contacts(c);
        });
        self.persist_alias_contacts_snapshot();
    }

    pub(super) fn handle_delete_alias_contact(&self, contact_id: &str) {
        let mut removed = false;
        self.mutate_and_notify(|c| {
            let before = c.all_alias_contacts.len();
            c.all_alias_contacts.retain(|ct| ct.id != contact_id);
            removed = c.all_alias_contacts.len() != before;
            if removed {
                recompute_alias_contacts(c);
            }
        });
        if removed {
            self.persist_alias_contacts_snapshot();
            self.push_snack("Contact removed from encrypted vault".into(), false);
        }
    }

    pub(super) fn handle_set_alias_label(
        &self,
        alias_id: &str,
        color_index: u8,
        raw_tags: &[String],
    ) {
        let id = alias_id.trim();
        if id.is_empty() {
            return;
        }
        let clean = sanitize_alias_label(color_index, raw_tags);
        let removed = clean.is_empty();
        self.mutate_and_notify(|c| {
            if removed {
                c.all_alias_labels.remove(id);
            } else {
                c.all_alias_labels.insert(id.to_string(), clean);
            }
            recompute_visible_aliases(c);
            recompute_selected_alias(c);
        });
        if let Ok(c) = self.core.read() {
            let _ = self.vault.save_alias_labels(&c.all_alias_labels);
        }
        if removed {
            self.push_snack("Local label cleared".into(), false);
        } else {
            self.push_snack("Local color & tags saved on device".into(), false);
        }
    }
}
