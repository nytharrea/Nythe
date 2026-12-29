use super::*;

impl NytheEngine {
    pub(super) async fn handle_refresh_recipients(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_recipients") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        self.mutate_and_notify(|c| {
            c.snapshot.is_refreshing = true;
        });
        let res = client.get_recipients().await;
        match res {
            Ok(recipients) => {
                let _ = self.vault.save_recipients(&recipients);
                self.mutate_and_notify(|c| {
                    c.all_recipients = recipients;
                    c.recipients_loaded = true;
                    c.snapshot.is_refreshing = false;
                    recompute_recipients(c);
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

    pub(super) async fn handle_add_recipient(&self, email: &str) {
        let _permit = match self.single_flight.try_acquire("add_recipient") {
            Some(p) => p,
            None => return,
        };
        let clean_email = match validate_email_basic(email) {
            Ok(e) => e,
            Err(e) => {
                self.push_snack(e.to_string(), true);
                return;
            }
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.create_recipient(&clean_email).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.push_snack(
                    format!("Added {clean_email} · check inbox for 6-digit verification code"),
                    false,
                );
                self.handle_refresh_recipients().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_send_recipient_otp(&self, recipient_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("rcp_otp:{recipient_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.send_recipient_otp(recipient_id).await;
        self.set_busy(false);
        match res {
            Ok(()) => self.push_snack("Verification code sent to recipient inbox".into(), false),
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_activate_recipient(&self, recipient_id: &str, raw_otp: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("rcp_act:{recipient_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let otp = match validate_activation_otp(raw_otp) {
            Ok(code) => code,
            Err(e) => {
                self.push_snack(e.to_string(), true);
                return;
            }
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.activate_recipient(recipient_id, &otp).await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.push_snack("Recipient verified".into(), false);
                self.handle_refresh_recipients().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_recipient_pgp(
        &self,
        recipient_id: &str,
        raw_pgp_key: &str,
        pgp_enabled: bool,
        pgp_inline: bool,
    ) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("rcp_pgp:{recipient_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let trimmed = raw_pgp_key.trim();
        let existing_hash = self
            .core
            .read()
            .ok()
            .and_then(|c| {
                c.all_recipients
                    .iter()
                    .find(|r| r.id == recipient_id)
                    .map(|r| r.pgp_key.clone())
            })
            .unwrap_or_default();

        // Mailx accepts: empty string (clear key), exact existing 64-char hash (keep stored key),
        // or a fresh armored PGP PUBLIC KEY BLOCK (v4 or PQC v6).
        let is_echoing_existing_hash = !existing_hash.is_empty() && trimmed == existing_hash;
        if !trimmed.is_empty()
            && !is_echoing_existing_hash
            && let Err(e) = validate_pgp_public_key_armor(trimmed)
        {
            self.push_snack(e.to_string(), true);
            return;
        }
        let effective_enabled = if trimmed.is_empty() {
            false
        } else {
            pgp_enabled
        };

        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client
            .update_recipient(recipient_id, trimmed, effective_enabled, pgp_inline)
            .await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.push_snack("Recipient PGP settings saved".into(), false);
                self.handle_refresh_recipients().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_delete_recipient(
        &self,
        recipient_id: &str,
        replacement_recipients: &str,
    ) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("rcp_del:{recipient_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client
            .delete_recipient(recipient_id, replacement_recipients.trim())
            .await;
        self.set_busy(false);

        match res {
            Ok(()) => {
                self.push_snack("Recipient deleted".into(), false);
                self.handle_refresh_recipients().await;
                self.handle_refresh_defaults().await;
                self.handle_refresh_aliases().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_refresh_domains(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_domains") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        self.mutate_and_notify(|c| {
            c.snapshot.is_refreshing = true;
        });
        let domains_res = client.get_domains().await;
        let dns_res = client.get_dns_config().await;
        match domains_res {
            Ok(domains) => {
                let _ = self.vault.save_domains(&domains);
                if let Ok(ref dns) = dns_res {
                    let _ = self.vault.save_dns_config(dns);
                }
                self.mutate_and_notify(|c| {
                    c.all_domains = domains;
                    c.domains_loaded = true;
                    if let Ok(dns) = dns_res {
                        c.snapshot.dns_config = dns_config_to_snapshot(&dns);
                    }
                    c.snapshot.is_refreshing = false;
                    recompute_domains(c);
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

    pub(super) async fn handle_add_domain(&self, raw_name: &str) {
        let _permit = match self.single_flight.try_acquire("add_domain") {
            Some(p) => p,
            None => return,
        };
        let clean = match validate_fqdn(raw_name) {
            Ok(name) => name,
            Err(e) => {
                self.push_snack(e.to_string(), true);
                return;
            }
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.create_domain(&clean).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack(
                    format!("Added {clean} · configure DNS records to verify"),
                    false,
                );
                self.handle_refresh_domains().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    #[allow(clippy::too_many_arguments)]
    pub(super) async fn handle_update_domain(
        &self,
        domain_id: &str,
        description: &str,
        recipient: &str,
        from_name: &str,
        enabled: bool,
        catch_all: bool,
        create_alias: bool,
    ) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("upd_dom:{domain_id}"))
        {
            Some(p) => p,
            None => return,
        };
        if let Err(e) = validate_from_name(from_name) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client
            .update_domain(
                domain_id,
                description,
                recipient,
                from_name,
                enabled,
                catch_all,
                create_alias,
            )
            .await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack("Domain updated".into(), false);
                self.handle_refresh_domains().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_verify_domain_dns(&self, domain_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("verify_dns:{domain_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.verify_domain_dns(domain_id).await;
        self.set_busy(false);
        match res {
            Ok(outcome) => {
                let msg = outcome.message.clone();
                let all_passed = outcome.all_passed;
                self.mutate_and_notify(|c| {
                    c.snapshot.last_dns_verify = Some(DnsVerifyResultSnapshot {
                        domain_id: domain_id.to_string(),
                        all_passed,
                        message: outcome.message,
                        checks: outcome
                            .checks
                            .into_iter()
                            .map(|ch| DnsRecordCheckSnapshot {
                                name: ch.name,
                                passed: ch.passed,
                                error: ch.error,
                            })
                            .collect(),
                    });
                });
                self.push_snack(msg, !all_passed);
                self.handle_refresh_domains().await;
                self.handle_refresh_defaults().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_delete_domain(&self, domain_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("del_dom:{domain_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.delete_domain(domain_id).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack("Custom domain deleted".into(), false);
                self.handle_refresh_domains().await;
                self.handle_refresh_defaults().await;
                self.handle_refresh_aliases().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_refresh_blocklist(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_blocklist") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        self.mutate_and_notify(|c| {
            c.snapshot.is_refreshing = true;
        });
        let res = client.get_all_blocklist().await;
        match res {
            Ok(items) => {
                let _ = self.vault.save_blocklist(&items);
                self.mutate_and_notify(|c| {
                    c.all_blocklist = items;
                    c.blocklist_loaded = true;
                    c.snapshot.is_refreshing = false;
                    recompute_blocklist(c);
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

    pub(super) async fn handle_add_blocklist_item(
        &self,
        item_type: BlocklistType,
        raw_value: &str,
    ) {
        let _permit = match self.single_flight.try_acquire("add_blocklist") {
            Some(p) => p,
            None => return,
        };
        let clean = match normalize_and_validate_blocklist_entry(item_type, raw_value) {
            Ok(v) => v,
            Err(e) => {
                self.push_snack(e.to_string(), true);
                return;
            }
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.add_blocklist_item(item_type, &clean).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.push_snack(format!("Blocked {clean}"), false);
                self.handle_refresh_blocklist().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_delete_blocklist_item(&self, item_id: &str) {
        let _permit = match self.single_flight.try_acquire(format!("del_bl:{item_id}")) {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.delete_blocklist_item(item_id).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.all_blocklist.retain(|item| item.id != item_id);
                    recompute_blocklist(c);
                });
                if let Ok(c) = self.core.read() {
                    let _ = self.vault.save_blocklist(&c.all_blocklist);
                }
                self.push_snack("Removed from blocklist".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }
}
