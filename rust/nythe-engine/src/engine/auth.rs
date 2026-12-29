use super::*;

impl NytheEngine {
    pub(super) async fn handle_initialize(&self) {
        let prefs = self.vault.load_ui_prefs().unwrap_or_default().sanitized();
        let alert_prefs = self
            .vault
            .load_alert_prefs()
            .unwrap_or_default()
            .sanitized();
        let cached_contacts = self.vault.load_alias_contacts().unwrap_or_default();
        let cached_labels = self.vault.load_alias_labels().unwrap_or_default();
        let cached_read_notices: BTreeSet<String> = self
            .vault
            .load_read_notice_ids()
            .unwrap_or_default()
            .into_iter()
            .collect();
        self.mutate_and_notify(|c| {
            c.all_alias_contacts = cached_contacts;
            c.all_alias_labels = cached_labels;
            c.read_notice_ids = cached_read_notices;
            c.snapshot.ui_prefs = prefs_to_snapshot(prefs);
            c.snapshot.alert_prefs = alert_prefs_to_snapshot(alert_prefs);
        });

        let Ok(Some(saved)) = self.vault.load_session() else {
            self.notify_all();
            return;
        };
        let Ok(client) = MailxClient::new(&saved.server_url) else {
            return;
        };
        let client = Arc::new(client);
        let session_kind = match saved.kind {
            PersistedSessionKind::FullWeb => {
                client.set_session(AuthSession::FullWeb {
                    authn_cookie: saved.secret_token,
                    authntemp_ram_only: None,
                });
                SessionKindUi::FullWeb
            }
            PersistedSessionKind::AccessKeyApi => {
                client.set_session(AuthSession::AccessKeyApi {
                    bearer_token: saved.secret_token,
                });
                SessionKindUi::AccessKeyApi
            }
        };

        let vault_for_aliases = Arc::clone(&self.vault);
        let cached_aliases = tokio::task::spawn_blocking(move || {
            vault_for_aliases.load_aliases().unwrap_or_default()
        })
        .await
        .unwrap_or_default();
        let cached_user = self.vault.load_user().ok().flatten();
        let cached_sub = self.vault.load_subscription().ok().flatten();
        let cached_defaults = self.vault.load_defaults().ok().flatten();
        let cached_recipients = self.vault.load_recipients().unwrap_or_default();
        let cached_domains = self.vault.load_domains().unwrap_or_default();
        let cached_dns = self.vault.load_dns_config().ok().flatten();
        let cached_blocklist = self.vault.load_blocklist().unwrap_or_default();
        let cached_logs = self.vault.load_delivery_logs().unwrap_or_default();
        let cached_settings = self.vault.load_account_settings().ok().flatten();
        let cached_rules = self.vault.load_rules().unwrap_or_default();
        let cached_keys = self.vault.load_access_keys().unwrap_or_default();
        let cached_stats = self.vault.load_user_stats().ok().flatten();

        self.mutate_and_notify(|c| {
            c.client = Some(Arc::clone(&client));
            c.snapshot.server_url = saved.server_url.clone();
            c.snapshot.session_kind = session_kind;
            if let Some(u) = cached_user {
                c.snapshot.user_email = u.email;
                c.snapshot.totp_enabled = u.totp_enabled;
                c.snapshot.has_password = u.has_password;
            }
            if let Some(s) = cached_sub {
                c.snapshot.subscription = Some(subscription_to_snapshot(s));
            }
            if let Some(d) = cached_defaults {
                c.snapshot.defaults = defaults_to_snapshot(&d);
            }
            if let Some(dns) = cached_dns {
                c.snapshot.dns_config = dns_config_to_snapshot(&dns);
            }
            if let Some(set) = cached_settings {
                c.snapshot.account_settings = settings_to_snapshot(&set);
            }
            c.all_aliases = cached_aliases;
            c.all_recipients = cached_recipients;
            c.all_domains = cached_domains;
            c.all_blocklist = cached_blocklist;
            c.all_logs = cached_logs;
            c.all_rules = cached_rules;
            c.all_access_keys = cached_keys;
            c.server_stats = cached_stats;
            recompute_recipients(c);
            recompute_domains(c);
            recompute_blocklist(c);
            recompute_delivery_logs(c);
            recompute_rules(c);
            recompute_access_keys(c);
            recompute_visible_aliases(c);
            recompute_alias_contacts(c);
            recompute_stats(c);
            recompute_hygiene_audit(c);
        });

        self.bootstrap_session_data().await;
    }

    pub(super) async fn bootstrap_session_data(&self) {
        self.handle_refresh_defaults().await;
        self.handle_refresh_aliases().await;
        self.handle_refresh_announcements(true).await;
        let is_full = self
            .core
            .read()
            .map(|c| c.snapshot.session_kind == SessionKindUi::FullWeb)
            .unwrap_or(false);
        if is_full {
            self.handle_refresh_recipients().await;
            self.handle_refresh_stats().await;
            self.handle_refresh_account_settings().await;
        }
    }

    pub(super) async fn handle_check_health(&self, server_url: &str) {
        let _permit = match self.single_flight.try_acquire("health") {
            Some(p) => p,
            None => return,
        };
        let url = match validate_https_server_url(server_url) {
            Ok(u) => u,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        self.set_busy(true);
        let res = match MailxClient::new(&url) {
            Ok(client) => client.livez().await,
            Err(e) => Err(e),
        };
        self.set_busy(false);
        match res {
            Ok(()) => self.push_snack(format!("Connected to {url}"), false),
            Err(e) => self.set_error(e.to_string()),
        }
    }

    pub(super) async fn handle_sign_in_email(
        &self,
        server_url: &str,
        email: &str,
        password: SecretString,
        remember: bool,
    ) {
        let _permit = match self.single_flight.try_acquire("signin") {
            Some(p) => p,
            None => return,
        };
        let url = match validate_https_server_url(server_url) {
            Ok(u) => u,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        let clean_email = match validate_email_basic(email) {
            Ok(e) => e,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        if let Err(e) = validate_password(password.expose_secret()) {
            self.set_error(e.to_string());
            return;
        }
        let client = match MailxClient::new(&url) {
            Ok(c) => Arc::new(c),
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        self.set_busy(true);
        let outcome = client.login(&clean_email, &password, "", remember).await;
        self.set_busy(false);

        match outcome {
            Ok(LoginOutcome::TotpRequired) => {
                self.mutate_and_notify(|c| {
                    c.pending_totp = Some(PendingTotp {
                        server_url: url,
                        email: clean_email,
                        password,
                        remember,
                    });
                    c.snapshot.auth_mode = AuthUiMode::TotpChallenge;
                    c.snapshot.error_banner = None;
                });
            }
            Ok(LoginOutcome::Authenticated { authn_cookie }) => {
                self.finish_full_session_login(client, url, clean_email, authn_cookie)
                    .await;
            }
            Err(e) => self.set_error(e.to_string()),
        }
    }

    pub(super) async fn handle_submit_totp(&self, raw_code: &str) {
        let _permit = match self.single_flight.try_acquire("totp") {
            Some(p) => p,
            None => return,
        };
        let code = match validate_totp(raw_code) {
            Ok(c) => c,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        let pending = self.core.read().ok().and_then(|c| {
            c.pending_totp.as_ref().map(|p| {
                (
                    p.server_url.clone(),
                    p.email.clone(),
                    p.password.clone(),
                    p.remember,
                )
            })
        });
        let Some((url, email, password, remember)) = pending else {
            self.set_error("Sign-in session expired; please sign in again".into());
            return;
        };
        let client = match MailxClient::new(&url) {
            Ok(c) => Arc::new(c),
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        self.set_busy(true);
        let outcome = client.login(&email, &password, &code, remember).await;
        self.set_busy(false);

        match outcome {
            Ok(LoginOutcome::Authenticated { authn_cookie }) => {
                self.mutate_and_notify(|c| {
                    c.pending_totp = None;
                });
                self.finish_full_session_login(client, url, email, authn_cookie)
                    .await;
            }
            Ok(LoginOutcome::TotpRequired) => self.set_error("Invalid 2FA code".into()),
            Err(e) => self.set_error(e.to_string()),
        }
    }

    pub(super) async fn finish_full_session_login(
        &self,
        client: Arc<MailxClient>,
        server_url: String,
        email: String,
        authn_cookie: SecretString,
    ) {
        let _ = self.vault.save_session(&PersistedSession {
            kind: PersistedSessionKind::FullWeb,
            server_url: server_url.clone(),
            secret_token: authn_cookie,
        });
        let saved_contacts = self.vault.load_alias_contacts().unwrap_or_default();
        let saved_labels = self.vault.load_alias_labels().unwrap_or_default();
        self.mutate_and_notify(|c| {
            c.client = Some(Arc::clone(&client));
            c.all_alias_contacts = saved_contacts;
            c.all_alias_labels = saved_labels;
            c.snapshot.server_url = server_url;
            c.snapshot.user_email = email;
            c.snapshot.session_kind = SessionKindUi::FullWeb;
            c.snapshot.auth_mode = AuthUiMode::EmailPassword;
            c.snapshot.active_tab = AppTab::Aliases;
            c.snapshot.error_banner = None;
        });

        if let Ok(user) = client.get_user().await {
            let _ = self.vault.save_user(&user);
            self.mutate_and_notify(|c| {
                c.snapshot.user_email = user.email;
                c.snapshot.totp_enabled = user.totp_enabled;
                c.snapshot.has_password = user.has_password;
            });
        }
        if let Ok(sub) = client.get_subscription().await {
            let _ = self.vault.save_subscription(&sub);
            self.mutate_and_notify(|c| {
                c.snapshot.subscription = Some(subscription_to_snapshot(sub));
            });
        }
        self.bootstrap_session_data().await;
    }

    pub(super) async fn handle_sign_in_access_key(
        &self,
        server_url: &str,
        access_key: SecretString,
    ) {
        let _permit = match self.single_flight.try_acquire("signin_ak") {
            Some(p) => p,
            None => return,
        };
        let url = match validate_https_server_url(server_url) {
            Ok(u) => u,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        let clean_key = match validate_access_key(access_key.expose_secret()) {
            Ok(k) => SecretString::new(k),
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        let client = match MailxClient::new(&url) {
            Ok(c) => Arc::new(c),
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        self.set_busy(true);
        let auth = client.authenticate_access_key(&clean_key).await;
        self.set_busy(false);

        match auth {
            Ok(res) => {
                let _ = self.vault.save_session(&PersistedSession {
                    kind: PersistedSessionKind::AccessKeyApi,
                    server_url: url.clone(),
                    secret_token: SecretString::new(res.token),
                });
                let initial_defaults = DefaultsResponse {
                    domain: res.domain,
                    domains: res.domains,
                    custom_domains: res.custom_domains,
                    recipient: res.recipient,
                    recipients: res.recipients,
                    alias_format: res.alias_format,
                    ..DefaultsResponse::default()
                };
                let _ = self.vault.save_defaults(&initial_defaults);
                let saved_contacts = self.vault.load_alias_contacts().unwrap_or_default();
                let saved_labels = self.vault.load_alias_labels().unwrap_or_default();
                self.mutate_and_notify(|c| {
                    c.client = Some(Arc::clone(&client));
                    c.all_alias_contacts = saved_contacts;
                    c.all_alias_labels = saved_labels;
                    c.snapshot.server_url = url;
                    c.snapshot.user_email = "Access Key Session".into();
                    c.snapshot.session_kind = SessionKindUi::AccessKeyApi;
                    c.snapshot.active_tab = AppTab::Aliases;
                    c.snapshot.defaults = defaults_to_snapshot(&initial_defaults);
                    c.snapshot.error_banner = None;
                });
                self.handle_refresh_aliases().await;
            }
            Err(e) => self.set_error(e.to_string()),
        }
    }

    pub(super) async fn handle_initiate_reset(&self, server_url: &str, email: &str) {
        let url = match validate_https_server_url(server_url) {
            Ok(u) => u,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        let clean_email = match validate_email_basic(email) {
            Ok(e) => e,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        let client = match MailxClient::new(&url) {
            Ok(c) => c,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        self.set_busy(true);
        let res = client.initiate_password_reset(&clean_email).await;
        self.set_busy(false);
        match res {
            Ok(()) => self.push_snack(
                "If an account exists, a 32-character reset token was sent".into(),
                false,
            ),
            Err(e) => self.set_error(e.to_string()),
        }
    }

    pub(super) async fn handle_confirm_reset(
        &self,
        server_url: &str,
        token: SecretString,
        new_password: SecretString,
    ) {
        let url = match validate_https_server_url(server_url) {
            Ok(u) => u,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        let clean_token = match validate_reset_token(token.expose_secret()) {
            Ok(t) => SecretString::new(t),
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        if let Err(e) = validate_new_password(new_password.expose_secret()) {
            self.set_error(e.to_string());
            return;
        }
        let client = match MailxClient::new(&url) {
            Ok(c) => c,
            Err(e) => {
                self.set_error(e.to_string());
                return;
            }
        };
        self.set_busy(true);
        let res = client.reset_password(&clean_token, &new_password).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.auth_mode = AuthUiMode::EmailPassword;
                    c.snapshot.error_banner = None;
                });
                self.push_snack("Password updated; please sign in".into(), false);
            }
            Err(e) => self.set_error(e.to_string()),
        }
    }

    pub(super) fn handle_session_expired(&self) {
        let _ = self.vault.clear_session();
        self.mutate_and_notify(|c| {
            let current_prefs = c.snapshot.ui_prefs;
            let current_alert_prefs = c.snapshot.alert_prefs;
            let current_server_url = c.snapshot.server_url.clone();

            c.client = None;
            c.pending_totp = None;
            c.all_aliases.clear();
            c.all_recipients.clear();
            c.all_domains.clear();
            c.all_blocklist.clear();
            c.all_logs.clear();
            c.all_rules.clear();
            c.all_access_keys.clear();
            c.recipients_loaded = false;
            c.domains_loaded = false;
            c.blocklist_loaded = false;
            c.rules_loaded = false;
            c.logs_loaded = false;
            c.server_stats = None;
            c.snapshot = AppSnapshot {
                server_url: current_server_url,
                ui_prefs: current_prefs,
                alert_prefs: current_alert_prefs,
                ..AppSnapshot::default()
            };
        });
    }

    pub(super) async fn handle_sign_out(&self) {
        let (client, current_prefs) = match self.core.read() {
            Ok(c) => (c.client.clone(), c.snapshot.ui_prefs),
            Err(_) => (None, UiPrefsSnapshot::default()),
        };
        if let Some(c) = client {
            let _ = c.logout().await;
        }
        let _ = self.vault.wipe_all();
        self.mutate_and_notify(|c| {
            c.client = None;
            c.pending_totp = None;
            c.all_aliases.clear();
            c.all_alias_contacts.clear();
            c.all_alias_labels.clear();
            c.all_recipients.clear();
            c.all_domains.clear();
            c.all_blocklist.clear();
            c.all_logs.clear();
            c.all_rules.clear();
            c.all_access_keys.clear();
            c.read_notice_ids.clear();
            c.recipients_loaded = false;
            c.domains_loaded = false;
            c.blocklist_loaded = false;
            c.rules_loaded = false;
            c.logs_loaded = false;
            c.server_stats = None;
            c.snapshot = AppSnapshot {
                server_url: DEFAULT_MAILX_API_URL.to_string(),
                ui_prefs: current_prefs,
                ..AppSnapshot::default()
            };
        });
    }
}
