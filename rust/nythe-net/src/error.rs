use thiserror::Error;

use crate::rate_limit::RateLimitBucket;

#[derive(Debug, Error, Clone, PartialEq, Eq)]
pub enum MailxApiError {
    #[error("Server TLS certificate is not trusted by public WebPKI roots")]
    TlsUntrustedIssuer,
    #[error("Server TLS certificate has expired or is not yet valid")]
    TlsExpired,
    #[error("Server TLS certificate does not match hostname")]
    TlsNameMismatch,
    #[error("Cleartext HTTP is blocked; use https://")]
    CleartextHttpBlocked,
    #[error("Network is unavailable")]
    NetworkUnavailable,
    #[error("Request timed out")]
    Timeout,
    #[error("Session expired or invalid credentials")]
    Unauthenticated,
    #[error("Too many active sessions; sign out from another device first")]
    TooManySessions,
    #[error("Too many requests; retry in {retry_after_secs}s")]
    RateLimited {
        retry_after_secs: u64,
        bucket: RateLimitBucket,
    },
    #[error("Two-factor authentication code required")]
    TotpRequired,
    #[error("{}", if !*password && *passkey { "This account uses passkey-only step-up verification; confirm on mailx.net" } else { "Step-up verification required" })]
    StepUpRequired { password: bool, passkey: bool },
    #[error("Daily or account alias limit reached")]
    AliasLimitReached,
    #[error("Maximum 2 wildcard aliases reached for this domain")]
    WildcardLimitReached,
    #[error("Mailx subscription is inactive")]
    SubscriptionInactive,
    #[error("Validation failed: {0}")]
    ValidationError(String),
    #[error("Conflict: {0}")]
    Conflict(String),
    #[error("Action blocked by client scope policy: {0}")]
    ScopeViolation(String),
    #[error("Server error (HTTP {status})")]
    ServerError { status: u16 },
    #[error("Unexpected response format from server")]
    DecodeError,
}

impl MailxApiError {
    pub fn from_reqwest(err: &reqwest::Error) -> Self {
        if err.is_timeout() {
            return Self::Timeout;
        }
        let chain = collect_error_chain(err).to_lowercase();
        if chain.contains("expired") || chain.contains("notvalidyet") || chain.contains("not valid")
        {
            return Self::TlsExpired;
        }
        if chain.contains("notvalidforname")
            || chain.contains("hostname")
            || chain.contains("dnsname")
        {
            return Self::TlsNameMismatch;
        }
        if chain.contains("unknownissuer")
            || chain.contains("certificate")
            || chain.contains("invalidcertificate")
            || chain.contains("tls")
        {
            return Self::TlsUntrustedIssuer;
        }
        Self::NetworkUnavailable
    }

    pub fn from_http_error(
        status: u16,
        body: &str,
        retry_after_secs: Option<u64>,
        bucket: RateLimitBucket,
    ) -> Self {
        let parsed: serde_json::Value =
            serde_json::from_str(body).unwrap_or(serde_json::Value::Null);
        let code = parsed.get("code").and_then(serde_json::Value::as_i64);
        let message = parsed
            .get("error")
            .or_else(|| parsed.get("message"))
            .and_then(serde_json::Value::as_str)
            .unwrap_or("")
            .trim()
            .to_string();
        let lower = message.to_lowercase();

        if code == Some(70001) {
            return Self::TotpRequired;
        }
        if code == Some(80001) {
            let methods = parsed.get("methods");
            let password = methods
                .and_then(|m| m.get("password"))
                .and_then(serde_json::Value::as_bool)
                .unwrap_or(true);
            let passkey = methods
                .and_then(|m| m.get("passkey"))
                .and_then(serde_json::Value::as_bool)
                .unwrap_or(false);
            return Self::StepUpRequired { password, passkey };
        }
        if status == 401 {
            return Self::Unauthenticated;
        }
        if status == 429 {
            return Self::RateLimited {
                retry_after_secs: retry_after_secs.unwrap_or(60),
                bucket,
            };
        }
        if lower.contains("too many") && lower.contains("session") {
            return Self::TooManySessions;
        }
        if lower.contains("wildcard") && lower.contains("limit") {
            return Self::WildcardLimitReached;
        }
        if lower.contains("daily alias limit") || lower.contains("alias limit") {
            return Self::AliasLimitReached;
        }
        if lower.contains("subscription")
            && (lower.contains("inactive") || lower.contains("expired"))
        {
            return Self::SubscriptionInactive;
        }
        if status == 409 || lower.contains("already exists") {
            return Self::Conflict(if message.is_empty() {
                "resource already exists".into()
            } else {
                message
            });
        }
        if status == 400 || status == 422 {
            return Self::ValidationError(if message.is_empty() {
                format!("HTTP {status}")
            } else {
                message
            });
        }
        if status >= 500 {
            return Self::ServerError { status };
        }
        Self::ValidationError(if message.is_empty() {
            format!("HTTP {status}")
        } else {
            message
        })
    }
}

fn collect_error_chain(err: &(dyn std::error::Error + 'static)) -> String {
    let mut out = err.to_string();
    let mut cur = err.source();
    while let Some(next) = cur {
        out.push_str(" | ");
        out.push_str(&next.to_string());
        cur = next.source();
    }
    out
}
