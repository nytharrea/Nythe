use super::*;

impl NytheEngine {
    pub(super) async fn handle_refresh_access_keys(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_keys") {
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
        let res = client.get_access_keys().await;
        match res {
            Ok(keys) => {
                let _ = self.vault.save_access_keys(&keys);
                self.mutate_and_notify(|c| {
                    c.all_access_keys = keys;
                    c.snapshot.is_refreshing = false;
                    recompute_access_keys(c);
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

    pub(super) async fn handle_create_access_key(&self, name: &str, expires_at: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.create_access_key(name, expires_at).await;
        self.set_busy(false);
        match res {
            Ok(secret_key) => {
                let token_plain = secret_key.expose_secret().to_string();
                self.mutate_and_notify(|c| {
                    c.snapshot.last_created_access_key = Some(token_plain);
                });
                self.push_snack("Access key created — copy it now".into(), false);
                self.handle_refresh_access_keys().await;
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_delete_access_key(&self, key_id: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.delete_access_key(key_id).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.all_access_keys.retain(|k| k.id != key_id);
                    recompute_access_keys(c);
                });
                if let Ok(c) = self.core.read() {
                    let _ = self.vault.save_access_keys(&c.all_access_keys);
                }
                self.push_snack("Access key revoked".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_start_totp_enable(&self) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.totp_enable().await;
        self.set_busy(false);
        match res {
            Ok(setup) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.pending_totp_setup = Some(TotpSetupSnapshot {
                        secret: setup.secret,
                        account: setup.account,
                        uri: setup.uri,
                    });
                });
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_confirm_totp_enable(&self, otp: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.totp_enable_confirm(otp).await;
        self.set_busy(false);
        match res {
            Ok(backup) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.totp_enabled = true;
                    c.snapshot.pending_totp_setup = None;
                    c.snapshot.last_totp_backup = Some(backup.backup);
                });
                if let Ok(user) = client.get_user().await {
                    let _ = self.vault.save_user(&user);
                }
                self.push_snack("Two-factor authentication enabled".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_disable_totp(&self, otp: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.totp_disable(otp).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.totp_enabled = false;
                    c.snapshot.pending_totp_setup = None;
                    c.snapshot.last_totp_backup = None;
                });
                if let Ok(user) = client.get_user().await {
                    let _ = self.vault.save_user(&user);
                }
                self.push_snack("Two-factor authentication disabled".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_change_password(
        &self,
        old_password: SecretString,
        new_password: SecretString,
    ) {
        if let Err(e) = validate_new_password(new_password.expose_secret()) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.change_password(&old_password, &new_password).await;
        self.set_busy(false);
        match res {
            Ok(()) => self.push_snack("Account password updated".into(), false),
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_change_account_email(
        &self,
        current_password: SecretString,
        new_email: &str,
    ) {
        let clean = match validate_email_basic(new_email) {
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
        if let Err(e) = client.stepup_password(&current_password).await {
            self.set_busy(false);
            self.push_snack(e.to_string(), true);
            return;
        }
        let res = client.change_email(&clean).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.user_email = clean;
                    c.snapshot.awaiting_email_verification = true;
                });
                self.push_snack(
                    "Email updated — enter the 6-digit verification code sent to your new inbox"
                        .into(),
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_send_account_email_otp(&self) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.send_user_otp().await;
        self.set_busy(false);
        match res {
            Ok(()) => self.push_snack("Verification code sent to your email".into(), false),
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_verify_account_email_otp(&self, otp: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.activate_user(otp).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.awaiting_email_verification = false;
                });
                if let Ok(user) = client.get_user().await {
                    let _ = self.vault.save_user(&user);
                }
                self.push_snack("Account email verified".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_refresh_credentials(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_credentials") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        match client.get_credentials().await {
            Ok(list) => {
                let mut rows: Vec<PasskeyCredentialSnapshot> = list
                    .into_iter()
                    .map(|cred| PasskeyCredentialSnapshot {
                        id: cred.id,
                        created_at_iso: cred.created_at.map(|t| t.to_rfc3339()).unwrap_or_default(),
                    })
                    .collect();
                rows.sort_by(|a, b| b.created_at_iso.cmp(&a.created_at_iso));
                self.mutate_and_notify(|c| {
                    c.snapshot.credentials = rows;
                });
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_delete_credential(&self, credential_id: &str) {
        let _permit = match self
            .single_flight
            .try_acquire(format!("delete_credential:{credential_id}"))
        {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            self.push_snack("Full session required to manage passkeys".into(), true);
            return;
        }
        self.set_busy(true);
        let res = client.delete_credential(credential_id).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.credentials.retain(|k| k.id != credential_id);
                });
                self.push_snack("Passkey credential removed".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_request_account_deletion(
        &self,
        current_password: Option<SecretString>,
    ) {
        let _permit = match self.single_flight.try_acquire("request_account_deletion") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            self.push_snack("Full session required to delete account".into(), true);
            return;
        }
        self.set_busy(true);
        if let Some(pwd) = current_password
            && !pwd.expose_secret().is_empty()
            && let Err(e) = client.stepup_password(&pwd).await
        {
            self.set_busy(false);
            self.push_snack(e.to_string(), true);
            return;
        }
        let res = client.request_delete_user().await;
        self.set_busy(false);
        match res {
            Ok(otp) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.pending_delete_account_otp = Some(otp);
                });
                self.push_snack(
                    "Deletion confirmation code generated — review carefully before confirming"
                        .into(),
                    false,
                );
            }
            Err(MailxApiError::StepUpRequired {
                password: false,
                passkey: true,
            }) => {
                self.push_snack(
                    "Passkey-only accounts must complete deletion verification on mailx.net".into(),
                    true,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_confirm_account_deletion(&self, otp: &str) {
        let _permit = match self.single_flight.try_acquire("confirm_account_deletion") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            self.push_snack("Full session required to delete account".into(), true);
            return;
        }
        self.set_busy(true);
        let res = client.confirm_delete_user(otp).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                let current_prefs = self
                    .core
                    .read()
                    .map(|c| c.snapshot.ui_prefs)
                    .unwrap_or_default();
                let _ = self.vault.wipe_all();
                self.mutate_and_notify(|c| {
                    c.client = None;
                    c.pending_totp = None;
                    c.all_aliases.clear();
                    c.all_alias_contacts.clear();
                    c.all_recipients.clear();
                    c.all_domains.clear();
                    c.all_blocklist.clear();
                    c.all_logs.clear();
                    c.all_rules.clear();
                    c.all_access_keys.clear();
                    c.server_stats = None;
                    c.snapshot = AppSnapshot {
                        server_url: DEFAULT_MAILX_API_URL.to_string(),
                        ui_prefs: current_prefs,
                        ..AppSnapshot::default()
                    };
                });
                self.push_snack(
                    "Account permanently deleted and local vault wiped".into(),
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }
}
