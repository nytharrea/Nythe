use super::*;

impl NytheEngine {
    pub(super) async fn handle_switch_tab(&self, tab: AppTab) {
        let (fetch_stats, fetch_rcp, fetch_domains, fetch_bl, fetch_rules, fetch_settings) = {
            let Ok(c) = self.core.read() else {
                return;
            };
            let is_full = c.snapshot.session_kind == SessionKindUi::FullWeb;
            let mail_sec = c.snapshot.active_mail_section;
            (
                is_full && tab == AppTab::Stats && !c.snapshot.stats.has_server_stats,
                is_full
                    && tab == AppTab::Mail
                    && mail_sec == MailSection::Recipients
                    && !c.recipients_loaded,
                is_full
                    && tab == AppTab::Mail
                    && mail_sec == MailSection::Domains
                    && !c.domains_loaded,
                is_full
                    && tab == AppTab::Mail
                    && mail_sec == MailSection::Blocklist
                    && !c.blocklist_loaded,
                is_full && tab == AppTab::Rules && !c.rules_loaded,
                is_full && tab == AppTab::Settings && !c.snapshot.account_settings.has_loaded,
            )
        };
        self.mutate_and_notify(|c| {
            c.snapshot.active_tab = tab;
            c.snapshot.selected_alias_id = None;
            c.snapshot.selected_alias = None;
            if tab != AppTab::Aliases {
                c.snapshot.selected_bulk_ids.clear();
            }
        });
        if fetch_stats {
            self.handle_refresh_stats().await;
        }
        if fetch_rcp {
            self.handle_refresh_recipients().await;
        }
        if fetch_domains {
            self.handle_refresh_domains().await;
        }
        if fetch_bl {
            self.handle_refresh_blocklist().await;
        }
        if fetch_rules {
            self.handle_refresh_rules().await;
        }
        if fetch_settings {
            self.handle_refresh_account_settings().await;
        }
    }

    pub(super) async fn handle_set_mail_section(&self, section: MailSection) {
        let (fetch_rcp, fetch_domains, fetch_bl) = {
            let Ok(c) = self.core.read() else {
                return;
            };
            let is_full = c.snapshot.session_kind == SessionKindUi::FullWeb;
            (
                is_full && section == MailSection::Recipients && !c.recipients_loaded,
                is_full && section == MailSection::Domains && !c.domains_loaded,
                is_full && section == MailSection::Blocklist && !c.blocklist_loaded,
            )
        };
        self.mutate_and_notify(|c| {
            c.snapshot.active_mail_section = section;
        });
        if fetch_rcp {
            self.handle_refresh_recipients().await;
        }
        if fetch_domains {
            self.handle_refresh_domains().await;
        }
        if fetch_bl {
            self.handle_refresh_blocklist().await;
        }
    }

    pub(super) async fn handle_refresh_delivery_logs(&self, silent: bool) {
        let _permit = match self.single_flight.try_acquire("refresh_logs") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        if !silent {
            self.mutate_and_notify(|c| {
                c.snapshot.is_refreshing = true;
            });
        }
        let res = client.get_logs().await;
        match res {
            Ok(logs) => {
                let _ = self.vault.save_delivery_logs(&logs);
                self.mutate_and_notify(|c| {
                    c.all_logs = logs;
                    c.logs_loaded = true;
                    if !silent {
                        c.snapshot.is_refreshing = false;
                    }
                    recompute_delivery_logs(c);
                });
            }
            Err(e) => {
                if !silent {
                    self.mutate_and_notify(|c| {
                        c.snapshot.is_refreshing = false;
                    });
                    self.push_snack(e.to_string(), true);
                }
            }
        }
    }

    pub(super) async fn handle_clear_delivery_logs(&self) {
        let _permit = match self.single_flight.try_acquire("clear_logs") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.delete_all_logs().await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                let _ = self.vault.save_delivery_logs(&[]);
                self.mutate_and_notify(|c| {
                    c.all_logs.clear();
                    recompute_delivery_logs(c);
                });
                self.push_snack("All delivery logs cleared".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_refresh_account_settings(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_settings") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        match client.get_settings().await {
            Ok(settings) => {
                let _ = self.vault.save_account_settings(&settings);
                self.mutate_and_notify(|c| {
                    c.snapshot.account_settings = settings_to_snapshot(&settings);
                });
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
        if let Ok(sub) = client.get_subscription().await {
            let _ = self.vault.save_subscription(&sub);
            self.mutate_and_notify(|c| {
                c.snapshot.subscription = Some(subscription_to_snapshot(sub));
            });
        }
    }

    pub(super) async fn handle_update_default_domain(&self, domain: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.update_default_domain(domain).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack("Default domain updated".into(), false);
                self.handle_refresh_account_settings().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_default_recipient(&self, recipient: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.update_default_recipient(recipient).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack("Default recipient updated".into(), false);
                self.handle_refresh_account_settings().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_default_alias_format(&self, format: AliasFormat) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.update_default_alias_format(format).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack("Default alias format updated".into(), false);
                self.handle_refresh_account_settings().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_default_from_name(&self, from_name: &str) {
        if let Err(e) = validate_from_name(from_name) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.update_default_from_name(from_name).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack("Default From name updated".into(), false);
                self.handle_refresh_account_settings().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_block_trackers(&self, enabled: bool) {
        let Some(client) = self.active_client() else {
            return;
        };
        match client.update_block_trackers(enabled).await {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.account_settings.block_trackers = enabled;
                });
                self.persist_account_settings_snapshot();
                self.push_snack(
                    if enabled {
                        "Email tracker blocking enabled".into()
                    } else {
                        "Email tracker blocking disabled".into()
                    },
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_remove_header(&self, enabled: bool) {
        let Some(client) = self.active_client() else {
            return;
        };
        match client.update_remove_header(enabled).await {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.account_settings.remove_header = enabled;
                });
                self.persist_account_settings_snapshot();
                self.push_snack("Mailx header preference updated".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_log_issues(&self, enabled: bool) {
        let Some(client) = self.active_client() else {
            return;
        };
        match client.update_log_issues(enabled).await {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.account_settings.log_issues = enabled;
                });
                self.persist_account_settings_snapshot();
                self.push_snack(
                    if enabled {
                        "Delivery issue diagnostics enabled".into()
                    } else {
                        "Delivery issue diagnostics disabled".into()
                    },
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_list_unsubscribe_behaviour(&self, raw: i32) {
        let behaviour = match ListUnsubscribeBehaviour::try_from(raw) {
            Ok(b) => b,
            Err(msg) => {
                self.push_snack(msg.into(), true);
                return;
            }
        };
        let Some(client) = self.active_client() else {
            return;
        };
        match client.update_list_unsubscribe_behaviour(behaviour).await {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.account_settings.list_unsubscribe_behaviour = raw;
                });
                self.persist_account_settings_snapshot();
                self.push_snack("List-Unsubscribe behavior updated".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) fn persist_account_settings_snapshot(&self) {
        if let Ok(c) = self.core.read() {
            let s = &c.snapshot.account_settings;
            let _ = self.vault.save_account_settings(&AccountSettings {
                id: String::new(),
                domain: s.domain.clone(),
                recipient: s.recipient.clone(),
                from_name: s.from_name.clone(),
                alias_format: s.alias_format.as_wire().to_string(),
                log_issues: s.log_issues,
                remove_header: s.remove_header,
                list_unsubscribe_behaviour: s.list_unsubscribe_behaviour,
                block_trackers: s.block_trackers,
            });
        }
    }

    pub(super) async fn handle_fetch_log_file(&self, log_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("fetch_log_file:{log_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            self.push_snack("Full session required to inspect raw logs".into(), true);
            return;
        }
        self.set_busy(true);
        let res = client.get_log_file(log_id).await;
        self.set_busy(false);
        match res {
            Ok(content) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.active_log_file = Some(LogFileSnapshot {
                        log_id: log_id.to_string(),
                        content,
                    });
                });
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_export_aliases_csv(&self) {
        let _permit = match self.single_flight.try_acquire("export_aliases_csv") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            self.push_snack("Full session required to export aliases".into(), true);
            return;
        }
        self.set_busy(true);
        let res = client.export_aliases_csv().await;
        self.set_busy(false);
        match res {
            Ok(csv_text) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.last_exported_csv = Some(csv_text);
                });
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_import_aliases_csv(&self, csv_bytes: &[u8]) {
        let _permit = match self.single_flight.try_acquire("import_aliases_csv") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            self.push_snack("Full session required to import aliases".into(), true);
            return;
        }
        self.set_busy(true);
        let res = client.import_aliases_csv(csv_bytes).await;
        self.set_busy(false);
        match res {
            Ok(imported) => {
                let count = imported.count;
                let skipped_count = imported.skipped.len();
                let snap = AliasImportResultSnapshot {
                    message: imported.message,
                    count,
                    skipped: imported
                        .skipped
                        .into_iter()
                        .map(|s| AliasImportSkipSnapshot {
                            row: s.row,
                            alias: s.alias,
                            reason: s.reason,
                        })
                        .collect(),
                };
                self.mutate_and_notify(|c| {
                    c.snapshot.last_import_result = Some(snap);
                });
                if count > 0 {
                    self.handle_refresh_aliases().await;
                }
                let summary = if skipped_count > 0 {
                    format!("Imported {count} aliases ({skipped_count} skipped)")
                } else {
                    format!("Imported {count} aliases")
                };
                self.push_snack(summary, false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_refresh_stats(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_stats") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            self.mutate_and_notify(|c| {
                recompute_stats(c);
            });
            return;
        }
        self.mutate_and_notify(|c| {
            c.snapshot.is_refreshing = true;
        });
        let res = client.get_user_stats().await;
        match res {
            Ok(stats) => {
                let _ = self.vault.save_user_stats(&stats);
                self.mutate_and_notify(|c| {
                    c.server_stats = Some(stats);
                    c.snapshot.is_refreshing = false;
                    recompute_stats(c);
                });
            }
            Err(e) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.is_refreshing = false;
                });
                self.push_snack(e.to_string(), true);
            }
        }
    }

    pub(super) fn handle_set_ui_preferences(&self, prefs: UiPreferences) {
        let clean = prefs.sanitized();
        let _ = self.vault.save_ui_prefs(&clean);
        self.mutate_and_notify(|c| {
            c.snapshot.ui_prefs = prefs_to_snapshot(clean);
        });
    }

    pub(super) fn handle_set_alert_preferences(&self, prefs: AlertPreferences) {
        let clean = prefs.sanitized();
        let _ = self.vault.save_alert_prefs(&clean);
        if clean.enabled {
            let has_baseline = self.vault.load_activity_baseline().ok().flatten().is_some();
            if !has_baseline
                && let Ok(c) = self.core.read()
                && !c.all_aliases.is_empty()
            {
                let seed = build_activity_baseline(&c.all_aliases);
                let _ = self.vault.save_activity_baseline(&seed);
            }
        }
        self.mutate_and_notify(|c| {
            c.snapshot.alert_prefs = alert_prefs_to_snapshot(clean);
        });
    }

    /// Background-safe (cold-start compatible) alias activity poll.
    /// Fetches current alias stats from Mailx (works in both Full Session & Access Key modes),
    /// diffs against the encrypted SQLite vault baseline, persists the new baseline, and returns
    /// newly forwarded/blocked counts per alias without ever reading email contents.
    pub async fn poll_alias_activity(&self) -> Result<ActivityPollOutcome, String> {
        let _permit = self
            .single_flight
            .try_acquire("poll_alias_activity")
            .ok_or_else(|| "Activity check already in progress".to_string())?;

        let alert_prefs = self
            .vault
            .load_alert_prefs()
            .unwrap_or_default()
            .sanitized();
        let ui_prefs = self.vault.load_ui_prefs().unwrap_or_default().sanitized();
        let hide_details = alert_prefs.hide_alias_in_notification || ui_prefs.app_lock_enabled;

        let client = if let Some(active) = self.active_client() {
            active
        } else {
            let saved = self
                .vault
                .load_session()
                .map_err(|e| e.to_string())?
                .ok_or_else(|| "Not signed in".to_string())?;
            let fresh = MailxClient::new(&saved.server_url).map_err(|e| e.to_string())?;
            match saved.kind {
                PersistedSessionKind::FullWeb => {
                    fresh.set_session(AuthSession::FullWeb {
                        authn_cookie: saved.secret_token,
                        authntemp_ram_only: None,
                    });
                }
                PersistedSessionKind::AccessKeyApi => {
                    fresh.set_session(AuthSession::AccessKeyApi {
                        bearer_token: saved.secret_token,
                    });
                }
            }
            Arc::new(fresh)
        };

        let aliases = client.get_all_aliases().await.map_err(|e| e.to_string())?;
        let previous = self.vault.load_activity_baseline().ok().flatten();
        let (outcome, next_baseline) =
            compute_alias_activity_delta(&aliases, previous.as_ref(), &alert_prefs, hide_details);

        let aliases_for_db = aliases.clone();
        let vault_for_db = Arc::clone(&self.vault);
        let _ = tokio::task::spawn_blocking(move || {
            let _ = vault_for_db.replace_aliases(&aliases_for_db);
        })
        .await;
        let _ = self.vault.save_activity_baseline(&next_baseline);

        // Keep live foreground UI snapshot in sync if the engine is currently active
        if self.active_client().is_some() {
            self.mutate_and_notify(|c| {
                c.all_aliases = aliases;
                recompute_visible_aliases(c);
                recompute_selected_alias(c);
                recompute_alias_contacts(c);
                recompute_stats(c);
                recompute_hygiene_audit(c);
            });
        }

        Ok(outcome)
    }
}
