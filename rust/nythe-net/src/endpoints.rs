use crate::client::SessionScope;
use crate::error::MailxApiError;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum EndpointScope {
    Public,
    FullSession,
    AccessKeySession,
    ExcludedByPolicy,
    InternalServerOnly,
}

impl EndpointScope {
    pub const fn is_client_callable(self) -> bool {
        matches!(
            self,
            Self::Public | Self::FullSession | Self::AccessKeySession
        )
    }

    pub const fn allows_full_session(self) -> bool {
        matches!(self, Self::Public | Self::FullSession)
    }

    pub const fn allows_access_key(self) -> bool {
        matches!(self, Self::Public | Self::AccessKeySession)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct RouteSpec {
    pub method: &'static str,
    pub path: &'static str,
    pub scope: EndpointScope,
}

impl RouteSpec {
    const fn new(method: &'static str, path: &'static str, scope: EndpointScope) -> Self {
        Self {
            method,
            path,
            scope,
        }
    }
}

/// Complete 108-route inventory audited against `ivpn/mailx` `routes.go` (`593d037` / v1.15.6).
/// Cross-checked automatically by `tests/generated_contract.rs`.
pub const ALL_ROUTES: &[RouteSpec] = &[
    RouteSpec::new("GET", "/docs/*", EndpointScope::InternalServerOnly),
    RouteSpec::new("GET", "/livez", EndpointScope::Public),
    RouteSpec::new("GET", "/readyz", EndpointScope::InternalServerOnly),
    RouteSpec::new("GET", "/v1/accesskeys", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/accesskeys", EndpointScope::FullSession),
    RouteSpec::new("DELETE", "/v1/accesskeys/:id", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/alias", EndpointScope::FullSession),
    RouteSpec::new("DELETE", "/v1/alias/:id", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/alias/:id", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/alias/:id", EndpointScope::FullSession),
    RouteSpec::new("DELETE", "/v1/alias/:id/pause", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/alias/:id/pause", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/alias/:id/pin", EndpointScope::FullSession),
    RouteSpec::new("DELETE", "/v1/alias/forget/:id", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/alias/restore/:id", EndpointScope::FullSession),
    RouteSpec::new(
        "GET",
        "/v1/alias/wildcard-domain-info",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("GET", "/v1/aliases", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/aliases/bulk/delete",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "POST",
        "/v1/aliases/bulk/enable",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "POST",
        "/v1/aliases/bulk/forget",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("POST", "/v1/aliases/bulk/pin", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/aliases/bulk/restore",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("GET", "/v1/aliases/export", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/aliases/import", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/announcements", EndpointScope::Public),
    RouteSpec::new("POST", "/v1/api/alias", EndpointScope::AccessKeySession),
    RouteSpec::new(
        "DELETE",
        "/v1/api/alias/:id",
        EndpointScope::AccessKeySession,
    ),
    RouteSpec::new("PUT", "/v1/api/alias/:id", EndpointScope::AccessKeySession),
    RouteSpec::new(
        "PUT",
        "/v1/api/alias/:id/pin",
        EndpointScope::AccessKeySession,
    ),
    RouteSpec::new("GET", "/v1/api/aliases", EndpointScope::AccessKeySession),
    RouteSpec::new("POST", "/v1/api/authenticate", EndpointScope::Public),
    RouteSpec::new("GET", "/v1/api/defaults", EndpointScope::AccessKeySession),
    RouteSpec::new("POST", "/v1/api/logout", EndpointScope::AccessKeySession),
    RouteSpec::new(
        "POST",
        "/v1/block-domain-one-click/:alias",
        EndpointScope::InternalServerOnly,
    ),
    RouteSpec::new(
        "POST",
        "/v1/block-email-one-click/:alias",
        EndpointScope::InternalServerOnly,
    ),
    RouteSpec::new("GET", "/v1/blocklist", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/blocklist", EndpointScope::FullSession),
    RouteSpec::new("DELETE", "/v1/blocklist/:id", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/deactivate-one-click/:alias",
        EndpointScope::InternalServerOnly,
    ),
    RouteSpec::new("GET", "/v1/defaults", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/delete-one-click/:alias",
        EndpointScope::InternalServerOnly,
    ),
    RouteSpec::new("POST", "/v1/domain", EndpointScope::FullSession),
    RouteSpec::new("DELETE", "/v1/domain/:id", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/domain/:id", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/domain/:id/verify-dns",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("GET", "/v1/domains", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/domains/dns-config", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/email", EndpointScope::InternalServerOnly),
    RouteSpec::new(
        "POST",
        "/v1/email/domain/check",
        EndpointScope::InternalServerOnly,
    ),
    RouteSpec::new("POST", "/v1/initiatepasswordreset", EndpointScope::Public),
    RouteSpec::new("GET", "/v1/log/file/:id", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/login", EndpointScope::Public),
    RouteSpec::new("POST", "/v1/login/begin", EndpointScope::ExcludedByPolicy),
    RouteSpec::new("POST", "/v1/login/finish", EndpointScope::ExcludedByPolicy),
    RouteSpec::new("POST", "/v1/login/passkey/begin", EndpointScope::Public),
    RouteSpec::new("POST", "/v1/login/passkey/finish", EndpointScope::Public),
    RouteSpec::new("DELETE", "/v1/logs", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/logs", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/pasession/add",
        EndpointScope::InternalServerOnly,
    ),
    RouteSpec::new("POST", "/v1/recipient", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/recipient", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/recipient/:id", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/recipient/activate/:id",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "PUT",
        "/v1/recipient/delete/:id",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "POST",
        "/v1/recipient/sendotp/:id",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("GET", "/v1/recipients", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/register", EndpointScope::ExcludedByPolicy),
    RouteSpec::new("POST", "/v1/register/add", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/register/add/finish",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "POST",
        "/v1/register/begin",
        EndpointScope::ExcludedByPolicy,
    ),
    RouteSpec::new(
        "POST",
        "/v1/register/finish",
        EndpointScope::ExcludedByPolicy,
    ),
    RouteSpec::new("PUT", "/v1/resetpassword", EndpointScope::Public),
    RouteSpec::new(
        "PUT",
        "/v1/rotatepasession",
        EndpointScope::ExcludedByPolicy,
    ),
    RouteSpec::new("POST", "/v1/rule", EndpointScope::FullSession),
    RouteSpec::new("DELETE", "/v1/rule/:id", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/rule/:id", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/rule/:id/active", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/rules", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/rules/order", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/settings", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/settings", EndpointScope::FullSession),
    RouteSpec::new(
        "PUT",
        "/v1/settings/alias-format",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "PUT",
        "/v1/settings/block-trackers",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("PUT", "/v1/settings/domain", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/settings/from-name", EndpointScope::FullSession),
    RouteSpec::new(
        "PUT",
        "/v1/settings/list-unsubscribe-behaviour",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("PUT", "/v1/settings/log-issues", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/settings/recipient", EndpointScope::FullSession),
    RouteSpec::new(
        "PUT",
        "/v1/settings/remove-header",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("GET", "/v1/sub", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/sub/update", EndpointScope::ExcludedByPolicy),
    RouteSpec::new("GET", "/v1/user", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/user/activate", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/user/changeemail", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/user/changepassword", EndpointScope::FullSession),
    RouteSpec::new(
        "DELETE",
        "/v1/user/credential/:id",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("GET", "/v1/user/credentials", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/user/delete", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/user/delete/request",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("POST", "/v1/user/logout", EndpointScope::FullSession),
    RouteSpec::new("POST", "/v1/user/sendotp", EndpointScope::FullSession),
    RouteSpec::new("GET", "/v1/user/stats", EndpointScope::FullSession),
    RouteSpec::new(
        "POST",
        "/v1/user/stepup/passkey/begin",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "POST",
        "/v1/user/stepup/passkey/finish",
        EndpointScope::FullSession,
    ),
    RouteSpec::new(
        "POST",
        "/v1/user/stepup/password",
        EndpointScope::FullSession,
    ),
    RouteSpec::new("PUT", "/v1/user/totp/disable", EndpointScope::FullSession),
    RouteSpec::new("PUT", "/v1/user/totp/enable", EndpointScope::FullSession),
    RouteSpec::new(
        "PUT",
        "/v1/user/totp/enable/confirm",
        EndpointScope::FullSession,
    ),
];

pub fn find_route(method: &str, template_path: &str) -> Option<RouteSpec> {
    ALL_ROUTES
        .iter()
        .copied()
        .find(|r| r.method.eq_ignore_ascii_case(method) && r.path == template_path)
}

/// Runtime endpoint scope gate enforcing `EndpointScope` before any HTTP request is issued.
pub fn ensure_route_allowed(
    method: &str,
    template_path: &str,
    session_scope: SessionScope,
) -> Result<(), MailxApiError> {
    let Some(spec) = find_route(method, template_path) else {
        return Err(MailxApiError::ScopeViolation(format!(
            "unregistered route: {method} {template_path}"
        )));
    };
    if !spec.scope.is_client_callable() {
        return Err(MailxApiError::ScopeViolation(format!(
            "route {method} {template_path} is blocked by Nythe policy ({:?})",
            spec.scope
        )));
    }
    let allowed = match session_scope {
        SessionScope::Unauthenticated => spec.scope == EndpointScope::Public,
        SessionScope::FullWeb => spec.scope.allows_full_session(),
        SessionScope::AccessKeyApi => spec.scope.allows_access_key(),
    };
    if !allowed {
        return Err(MailxApiError::ScopeViolation(format!(
            "route {method} {template_path} requires {:?}, active session is {:?}",
            spec.scope, session_scope
        )));
    }
    Ok(())
}
