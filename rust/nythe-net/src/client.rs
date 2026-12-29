use std::sync::{Arc, OnceLock, RwLock};
use std::time::Duration;

#[cfg(feature = "self-updater")]
use nythe_domain::UpdateManifest;
use nythe_domain::{
    AccessKey, AccountSettings, Alias, AliasFormat, AliasImportResult, AliasList, AliasPauseReq,
    AliasPauseRes, Announcement, BlocklistItem, BlocklistList, BlocklistType, CreateAliasDraft,
    CreateAliasResponse, CustomDomain, CustomDomainSummary, DefaultsResponse, DeliveryLog,
    DnsConfig, DnsRecordCheck, DnsVerifyOutcome, ListUnsubscribeBehaviour, MAX_ALIAS_PAGE_LIMIT,
    MAX_BLOCKLIST_PAGE_LIMIT, MAX_BULK_ALIAS_IDS, ParsedNotice, PasskeyCredential, Recipient, Rule,
    RuleDraft, SecretString, Subscription, TotpBackup, TotpSetup, User, UserStats,
    WildcardDomainInfo, deserialize_null_default, normalize_and_validate_blocklist_entry,
    parse_announcement_notice, sanitize_announcement_html, sanitize_csv_export,
    validate_activation_otp, validate_create_alias_draft, validate_delete_user_otp,
    validate_email_basic, validate_fqdn, validate_from_name, validate_https_link,
    validate_https_server_url, validate_new_password, validate_password, validate_pause_request,
    validate_totp,
};
use reqwest::header::{
    ACCEPT, AUTHORIZATION, CONTENT_TYPE, COOKIE, HeaderMap, HeaderValue, RETRY_AFTER, SET_COOKIE,
};
use reqwest::{Method, Response};
use serde::{Deserialize, Serialize, de::DeserializeOwned};

use crate::endpoints::ensure_route_allowed;
use crate::error::MailxApiError;
use crate::rate_limit::{RateLimitBucket, RateLimitTracker};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SessionScope {
    Unauthenticated,
    FullWeb,
    AccessKeyApi,
}

/// Strictly separated session credentials:
/// - `FullWeb`: persistent `authn` cookie (+ RAM-only `authntemp`, never persisted to disk)
/// - `AccessKeyApi`: `Authorization: Bearer <token>`, never mixed with CookieStore
#[derive(Debug, Clone)]
pub enum AuthSession {
    Unauthenticated,
    FullWeb {
        authn_cookie: SecretString,
        authntemp_ram_only: Option<SecretString>,
    },
    AccessKeyApi {
        bearer_token: SecretString,
    },
}

impl AuthSession {
    pub fn scope(&self) -> SessionScope {
        match self {
            Self::Unauthenticated => SessionScope::Unauthenticated,
            Self::FullWeb { .. } => SessionScope::FullWeb,
            Self::AccessKeyApi { .. } => SessionScope::AccessKeyApi,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LoginOutcome {
    Authenticated { authn_cookie: SecretString },
    TotpRequired,
}

#[derive(Debug, Clone, Deserialize)]
pub struct AccessKeyAuthResponse {
    pub token: String,
    #[serde(default)]
    pub domain: String,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub domains: Vec<String>,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub custom_domains: Vec<CustomDomainSummary>,
    #[serde(default)]
    pub recipient: String,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub recipients: Vec<String>,
    #[serde(default)]
    pub alias_format: String,
}

#[derive(Serialize)]
struct LoginReq<'a> {
    email: &'a str,
    password: &'a str,
    otp: &'a str,
    remember: bool,
}

#[derive(Serialize)]
struct AccessKeyAuthReq<'a> {
    access_key: &'a str,
}

#[derive(Serialize)]
struct EmailOnlyReq<'a> {
    email: &'a str,
}

#[derive(Serialize)]
struct ResetPasswordReq<'a> {
    otp: &'a str,
    password: &'a str,
}

#[derive(Serialize)]
struct AliasPinReq {
    pinned: bool,
}

#[derive(Serialize)]
struct AliasEditReq<'a> {
    description: &'a str,
    enabled: bool,
    recipients: &'a str,
    from_name: &'a str,
}

#[derive(Serialize)]
struct AliasCreateReq<'a> {
    description: &'a str,
    enabled: bool,
    recipients: &'a str,
    from_name: &'a str,
    format: &'a str,
    domain: &'a str,
    #[serde(skip_serializing_if = "str::is_empty")]
    wildcard_local_part: &'a str,
    #[serde(skip_serializing_if = "str::is_empty")]
    wildcard_delimiter: &'a str,
    #[serde(skip_serializing_if = "str::is_empty")]
    local_part: &'a str,
}

#[derive(Serialize)]
struct BulkAliasIdsReq<'a> {
    ids: &'a [String],
}

#[derive(Serialize)]
struct BulkAliasEnabledReq<'a> {
    ids: &'a [String],
    enabled: bool,
}

#[derive(Serialize)]
struct BulkAliasPinReq<'a> {
    ids: &'a [String],
    pinned: bool,
}

#[derive(Serialize)]
struct ActivateOtpReq<'a> {
    otp: &'a str,
}

#[derive(Serialize)]
struct RecipientUpdateReq<'a> {
    id: &'a str,
    pgp_key: &'a str,
    pgp_enabled: bool,
    pgp_inline: bool,
}

#[derive(Serialize)]
struct DeleteRecipientReq<'a> {
    recipients: &'a str,
}

#[derive(Serialize)]
struct DomainCreateReq<'a> {
    name: &'a str,
}

#[derive(Serialize)]
struct DomainUpdateReq<'a> {
    id: &'a str,
    description: &'a str,
    recipient: &'a str,
    from_name: &'a str,
    enabled: bool,
    catch_all: bool,
    create_alias: bool,
}

#[derive(Deserialize)]
struct VerifyDnsRawRes {
    #[serde(default)]
    message: String,
    #[serde(default)]
    error: String,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    checks: Vec<DnsRecordCheck>,
}

#[derive(Serialize)]
struct BlocklistCreateReq<'a> {
    #[serde(rename = "type")]
    item_type: &'a str,
    value: &'a str,
}

#[derive(Serialize)]
struct SettingDomainReq<'a> {
    domain: &'a str,
}

#[derive(Serialize)]
struct SettingRecipientReq<'a> {
    recipient: &'a str,
}

#[derive(Serialize)]
struct SettingAliasFormatReq<'a> {
    alias_format: &'a str,
}

#[derive(Serialize)]
struct SettingFromNameReq<'a> {
    from_name: &'a str,
}

#[derive(Serialize)]
struct SettingBlockTrackersReq {
    block_trackers: bool,
}

#[derive(Serialize)]
struct SettingRemoveHeaderReq {
    remove_header: bool,
}

#[derive(Serialize)]
struct SettingLogIssuesReq {
    log_issues: bool,
}

#[derive(Serialize)]
struct SettingListUnsubscribeReq {
    list_unsubscribe_behaviour: i32,
}

#[derive(Serialize)]
struct RuleActiveReq {
    active: bool,
}

#[derive(Serialize)]
struct RuleOrderReq<'a> {
    ids: &'a [String],
}

#[derive(Deserialize)]
struct RuleMutationRes {
    rule: Rule,
}

#[derive(Serialize)]
struct AccessKeyCreateReq<'a> {
    name: &'a str,
    #[serde(skip_serializing_if = "str::is_empty")]
    expires_at: &'a str,
}

#[derive(Deserialize)]
struct AccessKeyCreateRes {
    #[serde(default)]
    token: String,
}

#[derive(Serialize)]
struct TotpOtpReq<'a> {
    otp: &'a str,
}

#[derive(Serialize)]
struct ChangePasswordReq<'a> {
    old_password: &'a str,
    password: &'a str,
}

#[derive(Serialize)]
struct StepUpPasswordReq<'a> {
    password: &'a str,
}

pub struct MailxClient {
    base_url: String,
    http: reqwest::Client,
    session: RwLock<AuthSession>,
    rate_limits: RateLimitTracker,
}

impl MailxClient {
    /// Production constructor: enforces strict `https://`-only and public WebPKI root CAs only
    /// (`rustls` + `ring` + `webpki-roots`). Reuses a process-wide pooled client to avoid
    /// repeatedly rebuilding TLS root stores.
    pub fn new(raw_base_url: &str) -> Result<Self, MailxApiError> {
        let base_url = validate_https_server_url(raw_base_url).map_err(|e| match e {
            nythe_domain::ValidationError::CleartextHttpBlocked => {
                MailxApiError::CleartextHttpBlocked
            }
            other => MailxApiError::ValidationError(other.to_string()),
        })?;
        let http = shared_hardened_http_client(true)?;
        Ok(Self {
            base_url,
            http,
            session: RwLock::new(AuthSession::Unauthenticated),
            rate_limits: RateLimitTracker::new(),
        })
    }

    /// Test-only constructor allowing local `wiremock` HTTP servers while exercising
    /// identical request/response/scope/redaction logic.
    #[cfg(any(test, feature = "test-http"))]
    pub fn new_for_test(base_url: &str) -> Result<Self, MailxApiError> {
        let http = shared_hardened_http_client(false)?;
        Ok(Self {
            base_url: base_url.trim_end_matches('/').to_string(),
            http,
            session: RwLock::new(AuthSession::Unauthenticated),
            rate_limits: RateLimitTracker::new(),
        })
    }

    pub fn base_url(&self) -> &str {
        &self.base_url
    }

    pub fn set_session(&self, session: AuthSession) {
        if let Ok(mut guard) = self.session.write() {
            *guard = session;
        }
    }

    pub fn current_scope(&self) -> SessionScope {
        self.session
            .read()
            .map(|s| s.scope())
            .unwrap_or(SessionScope::Unauthenticated)
    }

    pub fn clear_session(&self) {
        self.set_session(AuthSession::Unauthenticated);
    }

    /// `GET /livez` — server reachability check.
    pub async fn livez(&self) -> Result<(), MailxApiError> {
        let resp = self
            .send_empty(Method::GET, "/livez", "/livez", RateLimitBucket::General)
            .await?;
        let status = resp.status().as_u16();
        if (200..300).contains(&status) {
            Ok(())
        } else {
            let text = resp.text().await.unwrap_or_default();
            Err(MailxApiError::from_http_error(
                status,
                &text,
                None,
                RateLimitBucket::General,
            ))
        }
    }

    /// `POST /v1/login` — supports `70001` TOTP challenge and captures `authn` cookie.
    pub async fn login(
        &self,
        email: &str,
        password: &SecretString,
        otp: &str,
        remember: bool,
    ) -> Result<LoginOutcome, MailxApiError> {
        let body = LoginReq {
            email,
            password: password.expose_secret(),
            otp,
            remember,
        };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/login",
                "/v1/login",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        let status = resp.status().as_u16();
        let retry_after = parse_retry_after(resp.headers());
        let authn_cookie = extract_cookie(resp.headers(), "authn");
        let text = resp.text().await.unwrap_or_default();

        if status == 200 {
            let cookie = authn_cookie.ok_or(MailxApiError::Unauthenticated)?;
            self.set_session(AuthSession::FullWeb {
                authn_cookie: cookie.clone(),
                authntemp_ram_only: None,
            });
            return Ok(LoginOutcome::Authenticated {
                authn_cookie: cookie,
            });
        }

        let err = MailxApiError::from_http_error(status, &text, retry_after, RateLimitBucket::Auth);
        if err == MailxApiError::TotpRequired {
            return Ok(LoginOutcome::TotpRequired);
        }
        if let MailxApiError::RateLimited {
            retry_after_secs,
            bucket,
        } = err
        {
            self.rate_limits.record_429(bucket, retry_after_secs);
        }
        Err(err)
    }

    /// `POST /v1/api/authenticate` — exchanges 85-char Access Key for Bearer token + defaults.
    pub async fn authenticate_access_key(
        &self,
        access_key: &SecretString,
    ) -> Result<AccessKeyAuthResponse, MailxApiError> {
        let body = AccessKeyAuthReq {
            access_key: access_key.expose_secret(),
        };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/api/authenticate",
                "/v1/api/authenticate",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        let parsed: AccessKeyAuthResponse = self
            .parse_json_response(resp, RateLimitBucket::Auth)
            .await?;
        if parsed.token.is_empty() {
            return Err(MailxApiError::Unauthenticated);
        }
        self.set_session(AuthSession::AccessKeyApi {
            bearer_token: SecretString::new(parsed.token.clone()),
        });
        Ok(parsed)
    }

    /// `POST /v1/user/logout` or `POST /v1/api/logout` depending on active session scope.
    pub async fn logout(&self) -> Result<(), MailxApiError> {
        let template = match self.current_scope() {
            SessionScope::FullWeb => "/v1/user/logout",
            SessionScope::AccessKeyApi => "/v1/api/logout",
            SessionScope::Unauthenticated => return Ok(()),
        };
        let resp = self
            .send_empty(Method::POST, template, template, RateLimitBucket::General)
            .await;
        self.clear_session();
        let resp = resp?;
        let status = resp.status().as_u16();
        if (200..300).contains(&status) || status == 401 {
            Ok(())
        } else {
            let text = resp.text().await.unwrap_or_default();
            Err(MailxApiError::from_http_error(
                status,
                &text,
                None,
                RateLimitBucket::General,
            ))
        }
    }

    /// `POST /v1/initiatepasswordreset`
    pub async fn initiate_password_reset(&self, email: &str) -> Result<(), MailxApiError> {
        let body = EmailOnlyReq { email };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/initiatepasswordreset",
                "/v1/initiatepasswordreset",
                &body,
                RateLimitBucket::OtpSecurity,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::OtpSecurity)
            .await
    }

    /// `PUT /v1/resetpassword` (32-char token + Mailx v1.15.6 password policy)
    pub async fn reset_password(
        &self,
        token: &SecretString,
        new_password: &SecretString,
    ) -> Result<(), MailxApiError> {
        validate_new_password(new_password.expose_secret())
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = ResetPasswordReq {
            otp: token.expose_secret(),
            password: new_password.expose_secret(),
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/resetpassword",
                "/v1/resetpassword",
                &body,
                RateLimitBucket::OtpSecurity,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::OtpSecurity)
            .await
    }

    /// `GET /v1/user` (FullSession only)
    pub async fn get_user(&self) -> Result<User, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/user",
                "/v1/user",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `GET /v1/sub` (Read-only subscription status, FullSession only)
    pub async fn get_subscription(&self) -> Result<Subscription, MailxApiError> {
        let resp = self
            .send_empty(Method::GET, "/v1/sub", "/v1/sub", RateLimitBucket::General)
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `GET /v1/defaults` or `GET /v1/api/defaults`
    pub async fn get_defaults(&self) -> Result<DefaultsResponse, MailxApiError> {
        let template = match self.current_scope() {
            SessionScope::AccessKeyApi => "/v1/api/defaults",
            _ => "/v1/defaults",
        };
        let resp = self
            .send_empty(Method::GET, template, template, RateLimitBucket::General)
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// Fetches all aliases across 1-based pages (`limit = 1000`, `status = all`; Mailx computes `offset = (page - 1) * limit`).
    /// Automatically chooses `/v1/aliases` vs `/v1/api/aliases` based on session scope.
    pub async fn get_all_aliases(&self) -> Result<Vec<Alias>, MailxApiError> {
        let template = match self.current_scope() {
            SessionScope::AccessKeyApi => "/v1/api/aliases",
            _ => "/v1/aliases",
        };
        let mut all = Vec::new();
        let mut page: u32 = 1;

        loop {
            let path_with_query = format!(
                "{template}?limit={MAX_ALIAS_PAGE_LIMIT}&page={page}&status=all&sort_by=created_at&sort_order=DESC"
            );
            let resp = self
                .send_empty(
                    Method::GET,
                    template,
                    &path_with_query,
                    RateLimitBucket::General,
                )
                .await?;
            let batch: AliasList = self
                .parse_json_response(resp, RateLimitBucket::General)
                .await?;
            let fetched = batch.aliases.len();
            all.extend(batch.aliases);
            if fetched == 0 || (all.len() as u64) >= batch.total || page >= 50 {
                break;
            }
            page += 1;
        }
        Ok(all)
    }

    /// `GET /v1/alias/:id` — fast single-alias refresh (FullSession only).
    pub async fn get_alias(&self, id: &str) -> Result<Alias, MailxApiError> {
        let clean_id = id.trim();
        if clean_id.is_empty()
            || clean_id.contains('/')
            || clean_id.contains("..")
            || clean_id.chars().any(char::is_whitespace)
        {
            return Err(MailxApiError::ValidationError("Invalid alias ID".into()));
        }
        let actual = format!("/v1/alias/{clean_id}");
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/alias/:id",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `PUT /v1/alias/:id` or `PUT /v1/api/alias/:id`
    pub async fn update_alias(
        &self,
        id: &str,
        description: &str,
        enabled: bool,
        recipients: &str,
        from_name: &str,
    ) -> Result<(), MailxApiError> {
        let (template, actual) = match self.current_scope() {
            SessionScope::AccessKeyApi => ("/v1/api/alias/:id", format!("/v1/api/alias/{id}")),
            _ => ("/v1/alias/:id", format!("/v1/alias/{id}")),
        };
        let body = AliasEditReq {
            description,
            enabled,
            recipients,
            from_name,
        };
        let resp = self
            .send_json(
                Method::PUT,
                template,
                &actual,
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/alias/:id/pin` or `PUT /v1/api/alias/:id/pin`
    pub async fn update_alias_pinned(&self, id: &str, pinned: bool) -> Result<(), MailxApiError> {
        let (template, actual) = match self.current_scope() {
            SessionScope::AccessKeyApi => {
                ("/v1/api/alias/:id/pin", format!("/v1/api/alias/{id}/pin"))
            }
            _ => ("/v1/alias/:id/pin", format!("/v1/alias/{id}/pin")),
        };
        let body = AliasPinReq { pinned };
        let resp = self
            .send_json(
                Method::PUT,
                template,
                &actual,
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `POST /v1/alias` or `POST /v1/api/alias`
    pub async fn create_alias(&self, draft: &CreateAliasDraft) -> Result<Alias, MailxApiError> {
        validate_create_alias_draft(draft)
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let template = match self.current_scope() {
            SessionScope::AccessKeyApi => "/v1/api/alias",
            _ => "/v1/alias",
        };
        let (wildcard_local_part, wildcard_delimiter) = if draft.format == AliasFormat::Wildcard {
            (
                draft.wildcard_local_part.trim(),
                draft.wildcard_delimiter.as_wire(),
            )
        } else {
            ("", "")
        };
        let local_part = if draft.format == AliasFormat::Custom {
            draft.local_part.trim()
        } else {
            ""
        };
        let body = AliasCreateReq {
            description: draft.description.trim(),
            enabled: draft.enabled,
            recipients: draft.recipients.trim(),
            from_name: draft.from_name.trim(),
            format: draft.format.as_wire(),
            domain: draft.domain.trim(),
            wildcard_local_part,
            wildcard_delimiter,
            local_part,
        };
        let resp = self
            .send_json(
                Method::POST,
                template,
                template,
                &body,
                RateLimitBucket::General,
            )
            .await?;
        let parsed: CreateAliasResponse = self
            .parse_json_response(resp, RateLimitBucket::General)
            .await?;
        Ok(parsed.alias)
    }

    /// `PUT /v1/alias/:id/pause` (FullSession only; value 1..=10, unit hours/days/weeks).
    pub async fn pause_alias(
        &self,
        id: &str,
        req: &AliasPauseReq,
    ) -> Result<AliasPauseRes, MailxApiError> {
        validate_pause_request(req).map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let actual = format!("/v1/alias/{id}/pause");
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/alias/:id/pause",
                &actual,
                req,
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `DELETE /v1/alias/:id/pause` (FullSession only).
    pub async fn unpause_alias(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/alias/{id}/pause");
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/alias/:id/pause",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `DELETE /v1/alias/:id` or `DELETE /v1/api/alias/:id` (soft delete to Trash).
    pub async fn delete_alias(&self, id: &str) -> Result<(), MailxApiError> {
        let (template, actual) = match self.current_scope() {
            SessionScope::AccessKeyApi => ("/v1/api/alias/:id", format!("/v1/api/alias/{id}")),
            _ => ("/v1/alias/:id", format!("/v1/alias/{id}")),
        };
        let resp = self
            .send_empty(Method::DELETE, template, &actual, RateLimitBucket::General)
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `POST /v1/alias/restore/:id` (FullSession only).
    pub async fn restore_alias(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/alias/restore/{id}");
        let resp = self
            .send_empty(
                Method::POST,
                "/v1/alias/restore/:id",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `DELETE /v1/alias/forget/:id` (FullSession only; deleted custom-domain aliases only).
    pub async fn forget_alias(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/alias/forget/{id}");
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/alias/forget/:id",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `POST /v1/aliases/bulk/enable` (FullSession only; auto-chunked <= 500 IDs).
    pub async fn bulk_set_enabled(
        &self,
        ids: &[String],
        enabled: bool,
    ) -> Result<(), MailxApiError> {
        for chunk in ids.chunks(MAX_BULK_ALIAS_IDS) {
            let body = BulkAliasEnabledReq {
                ids: chunk,
                enabled,
            };
            let resp = self
                .send_json(
                    Method::POST,
                    "/v1/aliases/bulk/enable",
                    "/v1/aliases/bulk/enable",
                    &body,
                    RateLimitBucket::General,
                )
                .await?;
            self.check_empty_ok(resp, RateLimitBucket::General).await?;
        }
        Ok(())
    }

    /// `POST /v1/aliases/bulk/pin` (FullSession only; auto-chunked <= 500 IDs).
    pub async fn bulk_set_pinned(&self, ids: &[String], pinned: bool) -> Result<(), MailxApiError> {
        for chunk in ids.chunks(MAX_BULK_ALIAS_IDS) {
            let body = BulkAliasPinReq { ids: chunk, pinned };
            let resp = self
                .send_json(
                    Method::POST,
                    "/v1/aliases/bulk/pin",
                    "/v1/aliases/bulk/pin",
                    &body,
                    RateLimitBucket::General,
                )
                .await?;
            self.check_empty_ok(resp, RateLimitBucket::General).await?;
        }
        Ok(())
    }

    /// `POST /v1/aliases/bulk/delete` (FullSession only; auto-chunked <= 500 IDs).
    pub async fn bulk_delete(&self, ids: &[String]) -> Result<(), MailxApiError> {
        self.send_bulk_ids("/v1/aliases/bulk/delete", ids).await
    }

    /// `POST /v1/aliases/bulk/restore` (FullSession only; auto-chunked <= 500 IDs).
    pub async fn bulk_restore(&self, ids: &[String]) -> Result<(), MailxApiError> {
        self.send_bulk_ids("/v1/aliases/bulk/restore", ids).await
    }

    /// `POST /v1/aliases/bulk/forget` (FullSession only; auto-chunked <= 500 IDs).
    pub async fn bulk_forget(&self, ids: &[String]) -> Result<(), MailxApiError> {
        self.send_bulk_ids("/v1/aliases/bulk/forget", ids).await
    }

    async fn send_bulk_ids(&self, endpoint: &str, ids: &[String]) -> Result<(), MailxApiError> {
        for chunk in ids.chunks(MAX_BULK_ALIAS_IDS) {
            let body = BulkAliasIdsReq { ids: chunk };
            let resp = self
                .send_json(
                    Method::POST,
                    endpoint,
                    endpoint,
                    &body,
                    RateLimitBucket::General,
                )
                .await?;
            self.check_empty_ok(resp, RateLimitBucket::General).await?;
        }
        Ok(())
    }

    /// `GET /v1/recipients` (FullSession only).
    pub async fn get_recipients(&self) -> Result<Vec<Recipient>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/recipients",
                "/v1/recipients",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_vec_response(resp, RateLimitBucket::General)
            .await
    }

    /// `POST /v1/recipient` (FullSession only).
    pub async fn create_recipient(&self, email: &str) -> Result<(), MailxApiError> {
        let body = EmailOnlyReq { email };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/recipient",
                "/v1/recipient",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `POST /v1/recipient/sendotp/:id` (FullSession only).
    pub async fn send_recipient_otp(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/recipient/sendotp/{id}");
        let resp = self
            .send_empty(
                Method::POST,
                "/v1/recipient/sendotp/:id",
                &actual,
                RateLimitBucket::OtpSecurity,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::OtpSecurity)
            .await
    }

    /// `POST /v1/recipient/activate/:id` (FullSession only; exact 6-char OTP).
    pub async fn activate_recipient(&self, id: &str, otp: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/recipient/activate/{id}");
        let body = ActivateOtpReq { otp };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/recipient/activate/:id",
                &actual,
                &body,
                RateLimitBucket::OtpSecurity,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::OtpSecurity)
            .await
    }

    /// `PUT /v1/recipient` (FullSession only; echoes 64-char hash to keep existing key,
    /// empty string to remove key, or armored public key block to replace).
    pub async fn update_recipient(
        &self,
        id: &str,
        pgp_key: &str,
        pgp_enabled: bool,
        pgp_inline: bool,
    ) -> Result<(), MailxApiError> {
        let body = RecipientUpdateReq {
            id,
            pgp_key,
            pgp_enabled,
            pgp_inline,
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/recipient",
                "/v1/recipient",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/recipient/delete/:id` (FullSession only; note `PUT`, NOT `DELETE`).
    pub async fn delete_recipient(
        &self,
        id: &str,
        replacement_recipients: &str,
    ) -> Result<(), MailxApiError> {
        let actual = format!("/v1/recipient/delete/{id}");
        let body = DeleteRecipientReq {
            recipients: replacement_recipients,
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/recipient/delete/:id",
                &actual,
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `GET /v1/user/stats` (FullSession only).
    pub async fn get_user_stats(&self) -> Result<UserStats, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/user/stats",
                "/v1/user/stats",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `GET /v1/domains` (FullSession only).
    pub async fn get_domains(&self) -> Result<Vec<CustomDomain>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/domains",
                "/v1/domains",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_vec_response(resp, RateLimitBucket::General)
            .await
    }

    /// `GET /v1/domains/dns-config` (FullSession only).
    pub async fn get_dns_config(&self) -> Result<DnsConfig, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/domains/dns-config",
                "/v1/domains/dns-config",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `POST /v1/domain` (FullSession only).
    pub async fn create_domain(&self, raw_name: &str) -> Result<(), MailxApiError> {
        let name =
            validate_fqdn(raw_name).map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = DomainCreateReq { name: &name };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/domain",
                "/v1/domain",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/domain/:id` (FullSession only).
    #[allow(clippy::too_many_arguments)]
    pub async fn update_domain(
        &self,
        id: &str,
        description: &str,
        recipient: &str,
        from_name: &str,
        enabled: bool,
        catch_all: bool,
        create_alias: bool,
    ) -> Result<(), MailxApiError> {
        validate_from_name(from_name).map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let actual = format!("/v1/domain/{id}");
        let body = DomainUpdateReq {
            id,
            description: description.trim(),
            recipient: recipient.trim(),
            from_name: from_name.trim(),
            enabled,
            catch_all,
            create_alias,
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/domain/:id",
                &actual,
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `POST /v1/domain/:id/verify-dns` (FullSession only).
    /// Mailx returns `checks` on BOTH HTTP 200 (all verified) and HTTP 400 (partial failure).
    pub async fn verify_domain_dns(&self, id: &str) -> Result<DnsVerifyOutcome, MailxApiError> {
        let actual = format!("/v1/domain/{id}/verify-dns");
        let resp = self
            .send_empty(
                Method::POST,
                "/v1/domain/:id/verify-dns",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        let status = resp.status().as_u16();
        let retry_after = parse_retry_after(resp.headers());
        let text = resp.text().await.unwrap_or_default();

        if (200..300).contains(&status) {
            let parsed: VerifyDnsRawRes =
                serde_json::from_str(&text).map_err(|_| MailxApiError::DecodeError)?;
            return Ok(DnsVerifyOutcome {
                all_passed: true,
                message: if parsed.message.is_empty() {
                    "DNS records verified".into()
                } else {
                    parsed.message
                },
                checks: parsed.checks,
            });
        }

        if status == 400
            && let Ok(parsed) = serde_json::from_str::<VerifyDnsRawRes>(&text)
            && !parsed.checks.is_empty()
        {
            return Ok(DnsVerifyOutcome {
                all_passed: false,
                message: if parsed.error.is_empty() {
                    "Some DNS records are still missing or propagating".into()
                } else {
                    parsed.error
                },
                checks: parsed.checks,
            });
        }

        let err =
            MailxApiError::from_http_error(status, &text, retry_after, RateLimitBucket::General);
        if let MailxApiError::RateLimited {
            retry_after_secs,
            bucket,
        } = err
        {
            self.rate_limits.record_429(bucket, retry_after_secs);
        }
        Err(err)
    }

    /// `DELETE /v1/domain/:id` (FullSession only).
    pub async fn delete_domain(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/domain/{id}");
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/domain/:id",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `GET /v1/blocklist` paginated across 1-based pages (`limit = 100`, max 1000 items).
    pub async fn get_all_blocklist(&self) -> Result<Vec<BlocklistItem>, MailxApiError> {
        let mut all = Vec::new();
        let mut page: u32 = 1;

        loop {
            let path = format!("/v1/blocklist?limit={MAX_BLOCKLIST_PAGE_LIMIT}&page={page}");
            let resp = self
                .send_empty(
                    Method::GET,
                    "/v1/blocklist",
                    &path,
                    RateLimitBucket::General,
                )
                .await?;
            let batch: BlocklistList = self
                .parse_json_response(resp, RateLimitBucket::General)
                .await?;
            let fetched = batch.items.len();
            all.extend(batch.items);
            if fetched == 0 || (all.len() as u64) >= batch.total || page >= 15 {
                break;
            }
            page += 1;
        }
        Ok(all)
    }

    /// `POST /v1/blocklist` (FullSession only).
    pub async fn add_blocklist_item(
        &self,
        item_type: BlocklistType,
        raw_value: &str,
    ) -> Result<(), MailxApiError> {
        let value = normalize_and_validate_blocklist_entry(item_type, raw_value)
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = BlocklistCreateReq {
            item_type: item_type.as_wire(),
            value: &value,
        };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/blocklist",
                "/v1/blocklist",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `DELETE /v1/blocklist/:id` (FullSession only).
    pub async fn delete_blocklist_item(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/blocklist/{id}");
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/blocklist/:id",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `GET /v1/logs` (FullSession only).
    pub async fn get_logs(&self) -> Result<Vec<DeliveryLog>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/logs",
                "/v1/logs",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_vec_response(resp, RateLimitBucket::General)
            .await
    }

    /// `DELETE /v1/logs` (FullSession only).
    pub async fn delete_all_logs(&self) -> Result<(), MailxApiError> {
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/logs",
                "/v1/logs",
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `GET /v1/settings` (FullSession only).
    pub async fn get_settings(&self) -> Result<AccountSettings, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/settings",
                "/v1/settings",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `PUT /v1/settings/domain` (FullSession only).
    pub async fn update_default_domain(&self, domain: &str) -> Result<(), MailxApiError> {
        let body = SettingDomainReq {
            domain: domain.trim(),
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/domain",
                "/v1/settings/domain",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/settings/recipient` (FullSession only).
    pub async fn update_default_recipient(&self, recipient: &str) -> Result<(), MailxApiError> {
        let body = SettingRecipientReq {
            recipient: recipient.trim(),
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/recipient",
                "/v1/settings/recipient",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/settings/alias-format` (FullSession only; `words`, `random`, or `uuid`).
    pub async fn update_default_alias_format(
        &self,
        format: AliasFormat,
    ) -> Result<(), MailxApiError> {
        let wire = match format {
            AliasFormat::Words | AliasFormat::Random | AliasFormat::Uuid => format.as_wire(),
            _ => {
                return Err(MailxApiError::ValidationError(
                    "Default alias format must be words, random, or uuid".into(),
                ));
            }
        };
        let body = SettingAliasFormatReq { alias_format: wire };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/alias-format",
                "/v1/settings/alias-format",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/settings/from-name` (FullSession only).
    pub async fn update_default_from_name(&self, from_name: &str) -> Result<(), MailxApiError> {
        validate_from_name(from_name).map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = SettingFromNameReq {
            from_name: from_name.trim(),
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/from-name",
                "/v1/settings/from-name",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/settings/block-trackers` (FullSession only).
    pub async fn update_block_trackers(&self, block_trackers: bool) -> Result<(), MailxApiError> {
        let body = SettingBlockTrackersReq { block_trackers };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/block-trackers",
                "/v1/settings/block-trackers",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/settings/remove-header` (FullSession only).
    pub async fn update_remove_header(&self, remove_header: bool) -> Result<(), MailxApiError> {
        let body = SettingRemoveHeaderReq { remove_header };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/remove-header",
                "/v1/settings/remove-header",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/settings/log-issues` (FullSession only).
    pub async fn update_log_issues(&self, log_issues: bool) -> Result<(), MailxApiError> {
        let body = SettingLogIssuesReq { log_issues };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/log-issues",
                "/v1/settings/log-issues",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/settings/list-unsubscribe-behaviour` (FullSession only; locked 0..=4 ordinals).
    pub async fn update_list_unsubscribe_behaviour(
        &self,
        behaviour: ListUnsubscribeBehaviour,
    ) -> Result<(), MailxApiError> {
        let body = SettingListUnsubscribeReq {
            list_unsubscribe_behaviour: behaviour as i32,
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/settings/list-unsubscribe-behaviour",
                "/v1/settings/list-unsubscribe-behaviour",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `GET /v1/rules` — lists all user automation rules in execution order (FullSession only).
    pub async fn get_rules(&self) -> Result<Vec<Rule>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/rules",
                "/v1/rules",
                RateLimitBucket::General,
            )
            .await?;
        let mut rules: Vec<Rule> = self
            .parse_json_vec_response(resp, RateLimitBucket::General)
            .await?;
        rules.sort_by_key(|r| r.order);
        Ok(rules)
    }

    /// `POST /v1/rule` — creates a new automation rule (FullSession only).
    pub async fn create_rule(&self, draft: &RuleDraft) -> Result<Rule, MailxApiError> {
        let resp = self
            .send_json(
                Method::POST,
                "/v1/rule",
                "/v1/rule",
                draft,
                RateLimitBucket::General,
            )
            .await?;
        let parsed: RuleMutationRes = self
            .parse_json_response(resp, RateLimitBucket::General)
            .await?;
        Ok(parsed.rule)
    }

    /// `PUT /v1/rule/:id` — replaces an existing rule's name, conditions, actions, and directions.
    pub async fn update_rule(&self, id: &str, draft: &RuleDraft) -> Result<Rule, MailxApiError> {
        let actual = format!("/v1/rule/{id}");
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/rule/:id",
                &actual,
                draft,
                RateLimitBucket::General,
            )
            .await?;
        let parsed: RuleMutationRes = self
            .parse_json_response(resp, RateLimitBucket::General)
            .await?;
        Ok(parsed.rule)
    }

    /// `PUT /v1/rule/:id/active` — enables or disables a rule.
    pub async fn set_rule_active(&self, id: &str, active: bool) -> Result<(), MailxApiError> {
        let actual = format!("/v1/rule/{id}/active");
        let body = RuleActiveReq { active };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/rule/:id/active",
                &actual,
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/rules/order` — updates rule execution priority order.
    pub async fn reorder_rules(&self, ids: &[String]) -> Result<(), MailxApiError> {
        let body = RuleOrderReq { ids };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/rules/order",
                "/v1/rules/order",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `DELETE /v1/rule/:id` — permanently deletes a rule.
    pub async fn delete_rule(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/rule/{id}");
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/rule/:id",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `GET /v1/accesskeys` — lists active API access keys (FullSession only).
    pub async fn get_access_keys(&self) -> Result<Vec<AccessKey>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/accesskeys",
                "/v1/accesskeys",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_vec_response(resp, RateLimitBucket::General)
            .await
    }

    /// `POST /v1/accesskeys` — creates a scoped API access key and returns its 85-char `id.token` once.
    pub async fn create_access_key(
        &self,
        name: &str,
        expires_at: &str,
    ) -> Result<SecretString, MailxApiError> {
        let clean_name = name.trim();
        if clean_name.is_empty() {
            return Err(MailxApiError::ValidationError(
                "Access key name is required".into(),
            ));
        }
        let body = AccessKeyCreateReq {
            name: clean_name,
            expires_at: expires_at.trim(),
        };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/accesskeys",
                "/v1/accesskeys",
                &body,
                RateLimitBucket::General,
            )
            .await?;
        let parsed: AccessKeyCreateRes = self
            .parse_json_response(resp, RateLimitBucket::General)
            .await?;
        if parsed.token.is_empty() {
            return Err(MailxApiError::DecodeError);
        }
        Ok(SecretString::new(parsed.token))
    }

    /// `DELETE /v1/accesskeys/:id` — server returns `200 OK` with empty `0`-byte body (`return nil`).
    pub async fn delete_access_key(&self, id: &str) -> Result<(), MailxApiError> {
        let actual = format!("/v1/accesskeys/{id}");
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/accesskeys/:id",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::General).await
    }

    /// `PUT /v1/user/totp/enable` — initiates TOTP 2FA setup and returns secret + `otpauth://` URI.
    pub async fn totp_enable(&self) -> Result<TotpSetup, MailxApiError> {
        let resp = self
            .send_empty(
                Method::PUT,
                "/v1/user/totp/enable",
                "/v1/user/totp/enable",
                RateLimitBucket::Auth,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::Auth).await
    }

    /// `PUT /v1/user/totp/enable/confirm` — confirms 6-digit TOTP code and returns recovery backup code.
    pub async fn totp_enable_confirm(&self, otp: &str) -> Result<TotpBackup, MailxApiError> {
        let clean =
            validate_totp(otp).map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = TotpOtpReq { otp: &clean };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/user/totp/enable/confirm",
                "/v1/user/totp/enable/confirm",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::Auth).await
    }

    /// `PUT /v1/user/totp/disable` — disables TOTP 2FA using current 6-digit TOTP or backup code.
    pub async fn totp_disable(&self, otp: &str) -> Result<(), MailxApiError> {
        let clean =
            validate_totp(otp).map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = TotpOtpReq { otp: &clean };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/user/totp/disable",
                "/v1/user/totp/disable",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::Auth).await
    }

    /// `PUT /v1/user/changepassword` — updates account password.
    pub async fn change_password(
        &self,
        old_password: &SecretString,
        new_password: &SecretString,
    ) -> Result<(), MailxApiError> {
        validate_new_password(new_password.expose_secret())
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = ChangePasswordReq {
            old_password: old_password.expose_secret(),
            password: new_password.expose_secret(),
        };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/user/changepassword",
                "/v1/user/changepassword",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::Auth).await
    }

    /// `POST /v1/user/stepup/password` — authorizes a sensitive action (like email change).
    pub async fn stepup_password(&self, password: &SecretString) -> Result<(), MailxApiError> {
        validate_password(password.expose_secret())
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = StepUpPasswordReq {
            password: password.expose_secret(),
        };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/user/stepup/password",
                "/v1/user/stepup/password",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::Auth).await
    }

    /// `PUT /v1/user/changeemail` — updates login email (requires recent step-up verification).
    pub async fn change_email(&self, email: &str) -> Result<(), MailxApiError> {
        let clean = validate_email_basic(email)
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = EmailOnlyReq { email: &clean };
        let resp = self
            .send_json(
                Method::PUT,
                "/v1/user/changeemail",
                "/v1/user/changeemail",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::Auth).await
    }

    /// `POST /v1/user/sendotp` — resends 6-digit account email verification OTP.
    pub async fn send_user_otp(&self) -> Result<(), MailxApiError> {
        let resp = self
            .send_empty(
                Method::POST,
                "/v1/user/sendotp",
                "/v1/user/sendotp",
                RateLimitBucket::Auth,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::Auth).await
    }

    /// `POST /v1/user/activate` — verifies account email with 6-digit OTP.
    pub async fn activate_user(&self, otp: &str) -> Result<(), MailxApiError> {
        let clean = validate_activation_otp(otp)
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = ActivateOtpReq { otp: &clean };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/user/activate",
                "/v1/user/activate",
                &body,
                RateLimitBucket::Auth,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::Auth).await
    }

    /// `GET /v1/announcements` — public Mailx service announcements (HTML stripped, HTTPS links only).
    pub async fn get_announcements(&self) -> Result<Vec<Announcement>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/announcements",
                "/v1/announcements",
                RateLimitBucket::General,
            )
            .await?;
        let raw: Vec<Announcement> = self
            .parse_json_vec_response(resp, RateLimitBucket::General)
            .await?;
        let cleaned = raw
            .into_iter()
            .map(|a| Announcement {
                title: a.title.trim().to_string(),
                body: sanitize_announcement_html(&a.body),
                link: validate_https_link(&a.link).unwrap_or_default(),
            })
            .filter(|a| !a.title.is_empty() || !a.body.is_empty())
            .collect();
        Ok(cleaned)
    }

    /// `GET /v1/announcements` parsed directly into structured XSS-free `ParsedNotice` blocks
    /// with extracted `- YYYY-MM-DD` date pills and whitelisted `https://` links.
    pub async fn get_parsed_announcements(&self) -> Result<Vec<ParsedNotice>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/announcements",
                "/v1/announcements",
                RateLimitBucket::General,
            )
            .await?;
        let raw: Vec<Announcement> = self
            .parse_json_vec_response(resp, RateLimitBucket::General)
            .await?;
        let parsed = raw
            .into_iter()
            .map(|a| parse_announcement_notice(&a.title, &a.body, &a.link))
            .filter(|n| !n.title.is_empty() || !n.blocks.is_empty())
            .collect();
        Ok(parsed)
    }

    /// `GET /v1/aliases/export` — exports all aliases as formula-sanitized CSV (FullSession only).
    pub async fn export_aliases_csv(&self) -> Result<String, MailxApiError> {
        self.preflight("GET", "/v1/aliases/export", RateLimitBucket::General)?;
        let url = format!("{}/v1/aliases/export", self.base_url);
        let mut req = self
            .http
            .request(Method::GET, &url)
            .header(ACCEPT, "text/csv, text/plain;q=0.9");
        req = self.attach_auth_headers(req);
        let resp = req
            .send()
            .await
            .map_err(|e| MailxApiError::from_reqwest(&e))?;
        let raw_csv = self
            .parse_text_response(resp, RateLimitBucket::General)
            .await?;
        Ok(sanitize_csv_export(&raw_csv))
    }

    /// `POST /v1/aliases/import` — uploads a CSV file (`file` multipart field) to import aliases (FullSession only).
    pub async fn import_aliases_csv(
        &self,
        csv_bytes: &[u8],
    ) -> Result<AliasImportResult, MailxApiError> {
        const MAX_IMPORT_BYTES: usize = 10 * 1024 * 1024;
        if csv_bytes.is_empty() {
            return Err(MailxApiError::ValidationError(
                "Selected CSV file is empty".into(),
            ));
        }
        if csv_bytes.len() > MAX_IMPORT_BYTES {
            return Err(MailxApiError::ValidationError(
                "CSV file exceeds the 10 MB upload limit".into(),
            ));
        }
        self.preflight("POST", "/v1/aliases/import", RateLimitBucket::General)?;

        let (content_type, body_bytes) = build_csv_multipart_body(csv_bytes);
        let content_type_hv =
            HeaderValue::from_str(&content_type).map_err(|_| MailxApiError::DecodeError)?;
        let url = format!("{}/v1/aliases/import", self.base_url);
        let mut req = self
            .http
            .request(Method::POST, &url)
            .header(CONTENT_TYPE, content_type_hv)
            .body(body_bytes);
        req = self.attach_auth_headers(req);
        let resp = req
            .send()
            .await
            .map_err(|e| MailxApiError::from_reqwest(&e))?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `GET /v1/log/file/:id` — downloads raw SMTP diagnostic log text (FullSession only).
    pub async fn get_log_file(&self, log_id: &str) -> Result<String, MailxApiError> {
        let clean_id = log_id.trim();
        if clean_id.is_empty()
            || clean_id.contains('/')
            || clean_id.contains("..")
            || clean_id.chars().any(char::is_whitespace)
        {
            return Err(MailxApiError::ValidationError("Invalid log ID".into()));
        }
        self.preflight("GET", "/v1/log/file/:id", RateLimitBucket::General)?;
        let url = format!("{}/v1/log/file/{clean_id}", self.base_url);
        let mut req = self
            .http
            .request(Method::GET, &url)
            .header(ACCEPT, "text/plain, */*;q=0.5");
        req = self.attach_auth_headers(req);
        let resp = req
            .send()
            .await
            .map_err(|e| MailxApiError::from_reqwest(&e))?;
        self.parse_text_response(resp, RateLimitBucket::General)
            .await
    }

    /// `GET /v1/alias/wildcard-domain-info?domain=...` — wildcard quota & used delimiters (FullSession only).
    pub async fn get_wildcard_domain_info(
        &self,
        domain: &str,
    ) -> Result<WildcardDomainInfo, MailxApiError> {
        let clean = domain.trim();
        if clean.is_empty()
            || !clean
                .chars()
                .all(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '-'))
        {
            return Err(MailxApiError::ValidationError(
                "Invalid domain parameter".into(),
            ));
        }
        let actual = format!("/v1/alias/wildcard-domain-info?domain={clean}");
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/alias/wildcard-domain-info",
                &actual,
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_response(resp, RateLimitBucket::General)
            .await
    }

    /// `GET /v1/user/credentials` — lists registered Passkey / WebAuthn credentials (FullSession only).
    pub async fn get_credentials(&self) -> Result<Vec<PasskeyCredential>, MailxApiError> {
        let resp = self
            .send_empty(
                Method::GET,
                "/v1/user/credentials",
                "/v1/user/credentials",
                RateLimitBucket::General,
            )
            .await?;
        self.parse_json_vec_response(resp, RateLimitBucket::General)
            .await
    }

    /// `DELETE /v1/user/credential/:id` — revokes a registered Passkey credential (FullSession only).
    pub async fn delete_credential(&self, credential_id: &str) -> Result<(), MailxApiError> {
        let clean_id = credential_id.trim();
        if clean_id.is_empty()
            || clean_id.contains('/')
            || clean_id.contains("..")
            || clean_id.chars().any(char::is_whitespace)
        {
            return Err(MailxApiError::ValidationError(
                "Invalid credential ID".into(),
            ));
        }
        let actual = format!("/v1/user/credential/{clean_id}");
        let resp = self
            .send_empty(
                Method::DELETE,
                "/v1/user/credential/:id",
                &actual,
                RateLimitBucket::Auth,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::Auth).await
    }

    /// `POST /v1/user/delete/request` — requests an 8-character confirmation code for account deletion.
    pub async fn request_delete_user(&self) -> Result<String, MailxApiError> {
        #[derive(Deserialize)]
        struct DeleteUserRequestRes {
            #[serde(default)]
            otp: String,
        }
        let resp = self
            .send_empty(
                Method::POST,
                "/v1/user/delete/request",
                "/v1/user/delete/request",
                RateLimitBucket::OtpSecurity,
            )
            .await?;
        let parsed: DeleteUserRequestRes = self
            .parse_json_response(resp, RateLimitBucket::OtpSecurity)
            .await?;
        if parsed.otp.trim().is_empty() {
            return Err(MailxApiError::DecodeError);
        }
        Ok(parsed.otp.trim().to_string())
    }

    /// `POST /v1/user/delete` — permanently deletes the Mailx account using the 8-char confirmation code.
    pub async fn confirm_delete_user(&self, otp: &str) -> Result<(), MailxApiError> {
        let clean = validate_delete_user_otp(otp)
            .map_err(|e| MailxApiError::ValidationError(e.to_string()))?;
        let body = ActivateOtpReq { otp: &clean };
        let resp = self
            .send_json(
                Method::POST,
                "/v1/user/delete",
                "/v1/user/delete",
                &body,
                RateLimitBucket::OtpSecurity,
            )
            .await?;
        self.check_empty_ok(resp, RateLimitBucket::OtpSecurity)
            .await
    }

    async fn send_empty(
        &self,
        method: Method,
        template_path: &str,
        actual_path: &str,
        bucket: RateLimitBucket,
    ) -> Result<Response, MailxApiError> {
        self.preflight(method.as_str(), template_path, bucket)?;
        let url = format!("{}{}", self.base_url, actual_path);
        let mut req = self.http.request(method, &url);
        req = self.attach_auth_headers(req);
        req.send()
            .await
            .map_err(|e| MailxApiError::from_reqwest(&e))
    }

    async fn send_json<T: Serialize>(
        &self,
        method: Method,
        template_path: &str,
        actual_path: &str,
        body: &T,
        bucket: RateLimitBucket,
    ) -> Result<Response, MailxApiError> {
        self.preflight(method.as_str(), template_path, bucket)?;
        let url = format!("{}{}", self.base_url, actual_path);
        let mut req = self.http.request(method, &url).json(body);
        req = self.attach_auth_headers(req);
        req.send()
            .await
            .map_err(|e| MailxApiError::from_reqwest(&e))
    }

    fn preflight(
        &self,
        method: &str,
        template_path: &str,
        bucket: RateLimitBucket,
    ) -> Result<(), MailxApiError> {
        ensure_route_allowed(method, template_path, self.current_scope())?;
        if let Some(remaining) = self.rate_limits.remaining_secs(bucket) {
            return Err(MailxApiError::RateLimited {
                retry_after_secs: remaining,
                bucket,
            });
        }
        Ok(())
    }

    fn attach_auth_headers(&self, builder: reqwest::RequestBuilder) -> reqwest::RequestBuilder {
        let Ok(session) = self.session.read() else {
            return builder;
        };
        match &*session {
            AuthSession::Unauthenticated => builder,
            AuthSession::FullWeb {
                authn_cookie,
                authntemp_ram_only,
            } => {
                let cookie_val = match authntemp_ram_only {
                    Some(temp) => format!(
                        "authn={}; authntemp={}",
                        authn_cookie.expose_secret(),
                        temp.expose_secret()
                    ),
                    None => format!("authn={}", authn_cookie.expose_secret()),
                };
                match HeaderValue::from_str(&cookie_val) {
                    Ok(hv) => builder.header(COOKIE, hv),
                    Err(_) => builder,
                }
            }
            AuthSession::AccessKeyApi { bearer_token } => {
                let header = format!("Bearer {}", bearer_token.expose_secret());
                match HeaderValue::from_str(&header) {
                    Ok(hv) => builder.header(AUTHORIZATION, hv),
                    Err(_) => builder,
                }
            }
        }
    }

    async fn parse_json_response<T: DeserializeOwned>(
        &self,
        resp: Response,
        bucket: RateLimitBucket,
    ) -> Result<T, MailxApiError> {
        let status = resp.status().as_u16();
        let retry_after = parse_retry_after(resp.headers());
        let text = resp.text().await.map_err(|_| MailxApiError::DecodeError)?;
        if !(200..300).contains(&status) {
            let err = MailxApiError::from_http_error(status, &text, retry_after, bucket);
            if let MailxApiError::RateLimited {
                retry_after_secs,
                bucket,
            } = err
            {
                self.rate_limits.record_429(bucket, retry_after_secs);
            }
            return Err(err);
        }
        serde_json::from_str(&text).map_err(|_| MailxApiError::DecodeError)
    }

    /// Tolerates Go `nil` slices serialized as top-level JSON `null` (`[]` default).
    async fn parse_json_vec_response<T: DeserializeOwned>(
        &self,
        resp: Response,
        bucket: RateLimitBucket,
    ) -> Result<Vec<T>, MailxApiError> {
        let parsed: Option<Vec<T>> = self.parse_json_response(resp, bucket).await?;
        Ok(parsed.unwrap_or_default())
    }

    async fn parse_text_response(
        &self,
        resp: Response,
        bucket: RateLimitBucket,
    ) -> Result<String, MailxApiError> {
        let status = resp.status().as_u16();
        let retry_after = parse_retry_after(resp.headers());
        let text = resp.text().await.map_err(|_| MailxApiError::DecodeError)?;
        if !(200..300).contains(&status) {
            let err = MailxApiError::from_http_error(status, &text, retry_after, bucket);
            if let MailxApiError::RateLimited {
                retry_after_secs,
                bucket,
            } = err
            {
                self.rate_limits.record_429(bucket, retry_after_secs);
            }
            return Err(err);
        }
        Ok(text)
    }

    async fn check_empty_ok(
        &self,
        resp: Response,
        bucket: RateLimitBucket,
    ) -> Result<(), MailxApiError> {
        let status = resp.status().as_u16();
        let retry_after = parse_retry_after(resp.headers());
        if (200..300).contains(&status) {
            return Ok(());
        }
        let text = resp.text().await.unwrap_or_default();
        let err = MailxApiError::from_http_error(status, &text, retry_after, bucket);
        if let MailxApiError::RateLimited {
            retry_after_secs,
            bucket,
        } = err
        {
            self.rate_limits.record_429(bucket, retry_after_secs);
        }
        Err(err)
    }
}

/// Fetches a GitHub Release `update.json` manifest over strict HTTPS + WebPKI roots,
/// automatically falling back to the GitHub Releases API (`api.github.com/repos/<owner>/<repo>/releases/latest`)
/// when `update.json` returns HTTP 404.
/// Used exclusively by the `github` flavor when compiled with Cargo feature `self-updater`.
#[cfg(feature = "self-updater")]
pub async fn fetch_update_manifest(manifest_url: &str) -> Result<UpdateManifest, MailxApiError> {
    let clean_url = validate_https_server_url(manifest_url).map_err(|e| match e {
        nythe_domain::ValidationError::CleartextHttpBlocked => MailxApiError::CleartextHttpBlocked,
        other => MailxApiError::ValidationError(other.to_string()),
    })?;
    let fallback_url = derive_github_releases_api_fallback(&clean_url);
    fetch_update_manifest_inner(&clean_url, fallback_url.as_deref(), true).await
}

#[cfg(all(feature = "self-updater", any(test, feature = "test-http")))]
pub async fn fetch_update_manifest_for_test(
    manifest_url: &str,
) -> Result<UpdateManifest, MailxApiError> {
    fetch_update_manifest_inner(manifest_url, None, false).await
}

#[cfg(all(feature = "self-updater", any(test, feature = "test-http")))]
pub async fn fetch_update_manifest_with_fallback_for_test(
    manifest_url: &str,
    fallback_api_url: &str,
) -> Result<UpdateManifest, MailxApiError> {
    fetch_update_manifest_inner(manifest_url, Some(fallback_api_url), false).await
}

#[cfg(feature = "self-updater")]
fn derive_github_releases_api_fallback(manifest_url: &str) -> Option<String> {
    let parsed = url::Url::parse(manifest_url).ok()?;
    if !parsed
        .host_str()
        .is_some_and(|h| h.eq_ignore_ascii_case("github.com"))
    {
        return None;
    }
    let mut segs = parsed.path_segments()?;
    let owner = segs.next()?.trim();
    let repo = segs.next()?.trim();
    if owner.is_empty() || repo.is_empty() {
        return None;
    }
    Some(format!(
        "https://api.github.com/repos/{owner}/{repo}/releases/latest"
    ))
}

#[cfg(feature = "self-updater")]
#[derive(Deserialize)]
struct GitHubReleaseApiRes {
    #[serde(default)]
    tag_name: String,
    #[serde(default)]
    html_url: String,
    #[serde(default)]
    body: String,
    #[serde(default)]
    published_at: String,
}

#[cfg(feature = "self-updater")]
async fn fetch_update_manifest_inner(
    url: &str,
    fallback_api_url: Option<&str>,
    https_only: bool,
) -> Result<UpdateManifest, MailxApiError> {
    let http = shared_update_http_client(https_only)?;
    let resp = http
        .get(url)
        .send()
        .await
        .map_err(|e| MailxApiError::from_reqwest(&e))?;
    let status = resp.status().as_u16();
    let text = resp.text().await.map_err(|_| MailxApiError::DecodeError)?;

    if status == 404
        && let Some(api_url) = fallback_api_url
    {
        let api_resp = http
            .get(api_url)
            .header(ACCEPT, "application/vnd.github+json")
            .send()
            .await
            .map_err(|e| MailxApiError::from_reqwest(&e))?;
        let api_status = api_resp.status().as_u16();
        let api_text = api_resp
            .text()
            .await
            .map_err(|_| MailxApiError::DecodeError)?;
        if !(200..300).contains(&api_status) {
            return Err(MailxApiError::from_http_error(
                api_status,
                &api_text,
                None,
                RateLimitBucket::General,
            ));
        }
        let gh: GitHubReleaseApiRes =
            serde_json::from_str(&api_text).map_err(|_| MailxApiError::DecodeError)?;
        let tag = gh.tag_name.trim().to_string();
        let latest_version = tag.trim_start_matches(['v', 'V']).to_string();
        let release_url = validate_https_link(&gh.html_url).unwrap_or_default();
        return Ok(UpdateManifest {
            latest_version,
            tag,
            release_url,
            published_at: gh.published_at.trim().to_string(),
            arm64_apk_url: String::new(),
            arm64_sha256: String::new(),
            universal_apk_url: String::new(),
            universal_sha256: String::new(),
            changelog: gh.body.trim().to_string(),
        });
    }

    if !(200..300).contains(&status) {
        return Err(MailxApiError::from_http_error(
            status,
            &text,
            None,
            RateLimitBucket::General,
        ));
    }
    let mut parsed: UpdateManifest =
        serde_json::from_str(&text).map_err(|_| MailxApiError::DecodeError)?;
    parsed.latest_version = parsed.latest_version.trim().to_string();
    parsed.tag = parsed.tag.trim().to_string();
    parsed.release_url = validate_https_link(&parsed.release_url).unwrap_or_default();
    parsed.published_at = parsed.published_at.trim().to_string();
    parsed.arm64_apk_url = validate_https_link(&parsed.arm64_apk_url).unwrap_or_default();
    parsed.universal_apk_url = validate_https_link(&parsed.universal_apk_url).unwrap_or_default();
    parsed.arm64_sha256 = parsed.arm64_sha256.trim().to_string();
    parsed.universal_sha256 = parsed.universal_sha256.trim().to_string();
    parsed.changelog = parsed.changelog.trim().to_string();
    Ok(parsed)
}

fn build_csv_multipart_body(csv_bytes: &[u8]) -> (String, Vec<u8>) {
    let mut boundary = String::from("----NytheCsvImportBoundary9f3c7a2e4b1d8056");
    let mut suffix = 0u32;
    while csv_bytes
        .windows(boundary.len())
        .any(|w| w == boundary.as_bytes())
    {
        suffix += 1;
        boundary = format!("----NytheCsvImportBoundary9f3c7a2e4b1d8056_{suffix}");
    }

    let mut body = Vec::with_capacity(csv_bytes.len() + 256);
    body.extend_from_slice(b"--");
    body.extend_from_slice(boundary.as_bytes());
    body.extend_from_slice(
        b"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"aliases.csv\"\r\nContent-Type: text/csv; charset=utf-8\r\n\r\n",
    );
    body.extend_from_slice(csv_bytes);
    body.extend_from_slice(b"\r\n--");
    body.extend_from_slice(boundary.as_bytes());
    body.extend_from_slice(b"--\r\n");

    let content_type = format!("multipart/form-data; boundary={boundary}");
    (content_type, body)
}

fn build_tls_config() -> Result<rustls::ClientConfig, MailxApiError> {
    static ROOT_STORE: OnceLock<Arc<rustls::RootCertStore>> = OnceLock::new();
    let root_store = ROOT_STORE.get_or_init(|| {
        Arc::new(rustls::RootCertStore::from_iter(
            webpki_roots::TLS_SERVER_ROOTS.iter().cloned(),
        ))
    });
    // `ring` is intentionally chosen for GPL-3.0 compatibility and clean Android NDK cross-compilation.
    #[allow(deprecated)]
    let provider = Arc::new(rustls::crypto::ring::default_provider());
    Ok(rustls::ClientConfig::builder_with_provider(provider)
        .with_safe_default_protocol_versions()
        .map_err(|_| MailxApiError::TlsUntrustedIssuer)?
        .with_root_certificates(Arc::clone(root_store))
        .with_no_client_auth())
}

fn shared_hardened_http_client(https_only: bool) -> Result<reqwest::Client, MailxApiError> {
    static HTTPS_POOL: OnceLock<Result<reqwest::Client, ()>> = OnceLock::new();
    static HTTP_TEST_POOL: OnceLock<Result<reqwest::Client, ()>> = OnceLock::new();

    let slot = if https_only {
        &HTTPS_POOL
    } else {
        &HTTP_TEST_POOL
    };
    slot.get_or_init(|| build_hardened_http_client(https_only).map_err(|_| ()))
        .clone()
        .map_err(|_| MailxApiError::NetworkUnavailable)
}

fn build_hardened_http_client(https_only: bool) -> Result<reqwest::Client, MailxApiError> {
    let tls_config = build_tls_config()?;
    let mut builder = reqwest::Client::builder()
        .tls_backend_preconfigured(tls_config)
        .https_only(https_only)
        .connect_timeout(Duration::from_secs(10))
        .timeout(Duration::from_secs(20))
        .redirect(reqwest::redirect::Policy::none())
        .user_agent(concat!(
            "Nythe/",
            env!("CARGO_PKG_VERSION"),
            " (Android; Unofficial Mailx Client)"
        ));

    let mut defaults = HeaderMap::new();
    defaults.insert(ACCEPT, HeaderValue::from_static("application/json"));
    builder = builder.default_headers(defaults);

    builder
        .build()
        .map_err(|_| MailxApiError::NetworkUnavailable)
}

#[cfg(feature = "self-updater")]
fn shared_update_http_client(https_only: bool) -> Result<reqwest::Client, MailxApiError> {
    static UPDATE_HTTPS_POOL: OnceLock<Result<reqwest::Client, ()>> = OnceLock::new();
    static UPDATE_TEST_POOL: OnceLock<Result<reqwest::Client, ()>> = OnceLock::new();

    let slot = if https_only {
        &UPDATE_HTTPS_POOL
    } else {
        &UPDATE_TEST_POOL
    };
    slot.get_or_init(|| build_update_http_client(https_only).map_err(|_| ()))
        .clone()
        .map_err(|_| MailxApiError::NetworkUnavailable)
}

#[cfg(feature = "self-updater")]
fn build_update_http_client(https_only: bool) -> Result<reqwest::Client, MailxApiError> {
    let tls_config = build_tls_config()?;
    let mut defaults = HeaderMap::new();
    defaults.insert(ACCEPT, HeaderValue::from_static("application/json"));

    reqwest::Client::builder()
        .tls_backend_preconfigured(tls_config)
        .https_only(https_only)
        .connect_timeout(Duration::from_secs(10))
        .timeout(Duration::from_secs(15))
        .redirect(reqwest::redirect::Policy::limited(5))
        .default_headers(defaults)
        .user_agent(concat!(
            "Nythe/",
            env!("CARGO_PKG_VERSION"),
            " (Android; Unofficial Mailx Client)"
        ))
        .build()
        .map_err(|_| MailxApiError::NetworkUnavailable)
}

fn parse_retry_after(headers: &HeaderMap) -> Option<u64> {
    headers
        .get(RETRY_AFTER)?
        .to_str()
        .ok()?
        .trim()
        .parse::<u64>()
        .ok()
}

fn extract_cookie(headers: &HeaderMap, name: &str) -> Option<SecretString> {
    let prefix = format!("{name}=");
    for val in headers.get_all(SET_COOKIE) {
        if let Ok(raw) = val.to_str()
            && let Some(rest) = raw.trim().strip_prefix(&prefix)
        {
            let token = rest.split(';').next().unwrap_or("").trim();
            if !token.is_empty() {
                return Some(SecretString::new(token));
            }
        }
    }
    None
}
