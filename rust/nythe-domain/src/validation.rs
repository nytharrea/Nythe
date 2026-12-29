use chrono::{DateTime, Utc};
use regex::Regex;
use std::sync::OnceLock;
use thiserror::Error;
use url::Url;

use crate::models::{
    ACCESS_KEY_EXACT_LEN, ACTIVATION_OTP_LEN, ActivityPollOutcome, AlertPreferences, Alias,
    AliasActivityBaselineEntry, AliasActivityEvent, AliasFilter, AliasFormat, AliasLabel,
    AliasPauseReq, AliasSort, BlocklistType, CreateAliasDraft, CustomDomain, DELETE_USER_OTP_LEN,
    DomainHealth, FormattedReverseAlias, HygieneAuditReport, HygieneIssue, HygieneIssueKind,
    MAX_FROM_NAME_CHARS, MAX_LOCAL_LABEL_COLOR, MAX_LOCAL_LABEL_TAGS, MAX_LOCAL_TAG_LEN,
    MAX_PAUSE_VALUE, MAX_RULE_ACTION_VALUE_LEN, MAX_RULE_ACTIONS, MAX_RULE_CONDITION_VALUE_LEN,
    MAX_RULE_CONDITION_VALUES, MAX_RULE_CONDITIONS, MAX_RULE_NAME_LEN, MAX_RULE_SUBJECT_LEN,
    MAX_RULES, MAX_WILDCARD_LOCAL_LEN, MIN_PAUSE_VALUE, MIN_WILDCARD_LOCAL_LEN, NoticeBlock,
    NoticeBlockKind, ParsedNotice, Recipient, RemovedTracker, Rule, RuleCondition, RuleDraft,
    RuleDryRunInput, RuleDryRunMatch, SmtpBounceDiagnosis, Subscription, SubscriptionSummary,
    SubscriptionUrgency, TrackersReport,
};

pub const DEFAULT_MAILX_API_URL: &str = "https://api.mailx.net";

#[derive(Debug, Error, Clone, PartialEq, Eq)]
pub enum ValidationError {
    #[error("Cleartext HTTP is blocked; HTTPS is required")]
    CleartextHttpBlocked,
    #[error("Invalid server URL: {0}")]
    InvalidServerUrl(String),
    #[error("Invalid email address")]
    InvalidEmail,
    #[error("Invalid domain name (enter a valid FQDN like example.com)")]
    InvalidDomainName,
    #[error("Password must be between 12 and 64 characters")]
    InvalidPasswordLength,
    #[error("Password must include uppercase, lowercase, a number, and a special character")]
    WeakPasswordComplexity,
    #[error("Access key must be exactly 85 characters (id.token)")]
    InvalidAccessKey,
    #[error("Reset token must be exactly 32 characters")]
    InvalidResetToken,
    #[error("TOTP code must be between 6 and 10 characters")]
    InvalidTotpCode,
    #[error("Verification code must be exactly 6 characters")]
    InvalidActivationOtp,
    #[error("Account deletion code must be exactly 8 characters")]
    InvalidDeleteOtp,
    #[error("Pause duration must be between 1 and 10")]
    InvalidPauseRange,
    #[error("From name exceeds 64 characters or contains forbidden control characters")]
    InvalidFromName,
    #[error("Private PGP keys are strictly rejected; paste a PUBLIC key block only")]
    PrivatePgpKeyRejected,
    #[error("Invalid PGP public key armor block")]
    InvalidPgpArmor,
    #[error("Select a domain for the alias")]
    DomainRequired,
    #[error("Select at least one verified recipient")]
    RecipientsRequired,
    #[error("Custom alias names require a verified custom domain")]
    CustomFormatRequiresCustomDomain,
    #[error("Custom local part must be 1 to 64 valid email characters")]
    InvalidAliasLocalPart,
    #[error("Wildcard suffix must be 6 to 12 letters or digits")]
    InvalidWildcardLocalPart,
    #[error("Wildcard aliases require a concrete prefix (replace '*') before sending")]
    WildcardAliasCannotSend,
    #[error("Target email local-part cannot contain '=' for Mailx reverse-alias routing")]
    TargetLocalContainsEquals,
    #[error("Generated reverse-alias local-part exceeds RFC 5321 limit (64 bytes)")]
    ReverseAliasTooLong,
    #[error("Rule validation error: {0}")]
    RuleLimitExceeded(String),
    #[error("Invalid or incomplete Mailx Trackers Report link")]
    InvalidTrackersReport,
}

/// Enforces strict `https://` server URLs (blocks cleartext `http://` and non-HTTP schemes).
pub fn validate_https_server_url(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return Ok(DEFAULT_MAILX_API_URL.to_string());
    }
    let parsed = Url::parse(trimmed)
        .map_err(|_| ValidationError::InvalidServerUrl("malformed URL".into()))?;
    match parsed.scheme() {
        "http" => return Err(ValidationError::CleartextHttpBlocked),
        "https" => {}
        other => {
            return Err(ValidationError::InvalidServerUrl(format!(
                "unsupported scheme '{other}'"
            )));
        }
    }
    if parsed.host_str().is_none() {
        return Err(ValidationError::InvalidServerUrl("missing host".into()));
    }
    if !parsed.username().is_empty() || parsed.password().is_some() {
        return Err(ValidationError::InvalidServerUrl(
            "embedded credentials are forbidden".into(),
        ));
    }
    let normalized = parsed.as_str().trim_end_matches('/').to_string();
    Ok(normalized)
}

pub fn validate_email_basic(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw.trim();
    let Some((local, domain)) = trimmed.split_once('@') else {
        return Err(ValidationError::InvalidEmail);
    };
    if local.is_empty()
        || domain.is_empty()
        || !domain.contains('.')
        || trimmed.chars().any(char::is_whitespace)
    {
        return Err(ValidationError::InvalidEmail);
    }
    Ok(trimmed.to_string())
}

/// Permissive length check for login / step-up verification of existing Mailx passwords.
pub fn validate_password(raw: &str) -> Result<(), ValidationError> {
    let len = raw.chars().count();
    if !(12..=64).contains(&len) {
        return Err(ValidationError::InvalidPasswordLength);
    }
    Ok(())
}

/// Strict Mailx v1.15.6 password policy for password change & password reset:
/// 12..=64 chars + at least one uppercase, lowercase, ASCII digit, and special character.
pub fn validate_new_password(raw: &str) -> Result<(), ValidationError> {
    validate_password(raw)?;
    let has_upper = raw.chars().any(|c| c.is_ascii_uppercase());
    let has_lower = raw.chars().any(|c| c.is_ascii_lowercase());
    let has_digit = raw.chars().any(|c| c.is_ascii_digit());
    let has_special = raw
        .chars()
        .any(|c| !c.is_ascii_alphanumeric() && !c.is_control());
    if !(has_upper && has_lower && has_digit && has_special) {
        return Err(ValidationError::WeakPasswordComplexity);
    }
    Ok(())
}

pub fn validate_access_key(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw.trim();
    if trimmed.len() != ACCESS_KEY_EXACT_LEN || !trimmed.contains('.') {
        return Err(ValidationError::InvalidAccessKey);
    }
    Ok(trimmed.to_string())
}

pub fn validate_totp(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw.trim();
    if !(6..=10).contains(&trimmed.len()) || !trimmed.chars().all(|c| c.is_ascii_alphanumeric()) {
        return Err(ValidationError::InvalidTotpCode);
    }
    Ok(trimmed.to_string())
}

pub fn validate_reset_token(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw.trim();
    if trimmed.len() != 32 {
        return Err(ValidationError::InvalidResetToken);
    }
    Ok(trimmed.to_string())
}

/// Validates Mailx `AliasPauseReq`: `value` strictly in `1..=10`.
pub fn validate_pause_request(req: &AliasPauseReq) -> Result<(), ValidationError> {
    if !(MIN_PAUSE_VALUE..=MAX_PAUSE_VALUE).contains(&req.value) {
        return Err(ValidationError::InvalidPauseRange);
    }
    Ok(())
}

/// Validates Mailx `from_name` (<= 64 Unicode chars, no control chars / CRLF).
pub fn validate_from_name(raw: &str) -> Result<(), ValidationError> {
    if raw.chars().count() > MAX_FROM_NAME_CHARS {
        return Err(ValidationError::InvalidFromName);
    }
    if raw.chars().any(char::is_control) {
        return Err(ValidationError::InvalidFromName);
    }
    Ok(())
}

/// Post-Quantum OpenPGP v6 (`gopenpgp/v3`, ML-KEM) compatible ASCII armor check:
/// strictly rejects private keys without rejecting v6 PQC public key packets.
pub fn validate_pgp_public_key_armor(raw: &str) -> Result<(), ValidationError> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return Ok(());
    }
    if trimmed.contains("PRIVATE KEY BLOCK") {
        return Err(ValidationError::PrivatePgpKeyRejected);
    }
    let has_begin = trimmed.starts_with("-----BEGIN PGP PUBLIC KEY BLOCK-----");
    let has_end = trimmed.ends_with("-----END PGP PUBLIC KEY BLOCK-----");
    if !has_begin || !has_end || trimmed.len() > 128 * 1024 {
        return Err(ValidationError::InvalidPgpArmor);
    }
    Ok(())
}

/// Validates Mailx 6-character recipient / account activation OTP.
pub fn validate_activation_otp(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw.trim();
    if trimmed.len() != ACTIVATION_OTP_LEN || !trimmed.chars().all(|c| c.is_ascii_alphanumeric()) {
        return Err(ValidationError::InvalidActivationOtp);
    }
    Ok(trimmed.to_string())
}

/// Validates Mailx 8-character permanent account deletion confirmation code (`POST /v1/user/delete`).
pub fn validate_delete_user_otp(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw.trim();
    if trimmed.len() != DELETE_USER_OTP_LEN || !trimmed.chars().all(|c| c.is_ascii_alphanumeric()) {
        return Err(ValidationError::InvalidDeleteOtp);
    }
    Ok(trimmed.to_string())
}

fn is_valid_rfc_local_part_char(c: char) -> bool {
    c.is_ascii_alphanumeric()
        || matches!(
            c,
            '.' | '_'
                | '-'
                | '+'
                | '!'
                | '#'
                | '$'
                | '%'
                | '&'
                | '\''
                | '*'
                | '/'
                | '='
                | '?'
                | '^'
                | '`'
                | '{'
                | '|'
                | '}'
                | '~'
        )
}

/// Validates a Mailx `POST /v1/alias` or `POST /v1/api/alias` draft before hitting the network.
pub fn validate_create_alias_draft(draft: &CreateAliasDraft) -> Result<(), ValidationError> {
    if draft.domain.trim().is_empty() {
        return Err(ValidationError::DomainRequired);
    }
    let has_valid_recipient = draft
        .recipients
        .split(',')
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .all(|email| validate_email_basic(email).is_ok())
        && draft.recipients.split(',').any(|s| !s.trim().is_empty());
    if !has_valid_recipient {
        return Err(ValidationError::RecipientsRequired);
    }
    validate_from_name(&draft.from_name)?;

    match draft.format {
        AliasFormat::Custom => {
            if !draft.is_custom_domain {
                return Err(ValidationError::CustomFormatRequiresCustomDomain);
            }
            let local = draft.local_part.trim();
            if local.is_empty()
                || local.len() > 64
                || local.starts_with('.')
                || local.ends_with('.')
                || local.contains("..")
                || !local.chars().all(is_valid_rfc_local_part_char)
            {
                return Err(ValidationError::InvalidAliasLocalPart);
            }
        }
        AliasFormat::Wildcard => {
            let suffix = draft.wildcard_local_part.trim();
            if !(MIN_WILDCARD_LOCAL_LEN..=MAX_WILDCARD_LOCAL_LEN).contains(&suffix.len())
                || !suffix.chars().all(|c| c.is_ascii_alphanumeric())
            {
                return Err(ValidationError::InvalidWildcardLocalPart);
            }
        }
        AliasFormat::Words | AliasFormat::Random | AliasFormat::Uuid => {}
    }
    Ok(())
}

/// Builds the exact `ivpn/mailx` reverse-alias sending address (`model/message.go:GenerateReplyTo`):
/// `alias_local+target_local=target_domain@alias_domain`.
pub fn build_send_from_alias_address(
    alias_email: &str,
    target_email: &str,
) -> Result<String, ValidationError> {
    let clean_alias = alias_email.trim();
    if clean_alias.starts_with('*') {
        return Err(ValidationError::WildcardAliasCannotSend);
    }
    let clean_alias = validate_email_basic(clean_alias)?;
    let clean_target = validate_email_basic(target_email)?;
    let (alias_local, alias_domain) = clean_alias
        .split_once('@')
        .ok_or(ValidationError::InvalidEmail)?;
    let (target_local, target_domain) = clean_target
        .split_once('@')
        .ok_or(ValidationError::InvalidEmail)?;
    if target_local.contains('=') {
        return Err(ValidationError::TargetLocalContainsEquals);
    }
    let reverse_local = format!("{alias_local}+{target_local}={target_domain}");
    if reverse_local.len() > 64 {
        return Err(ValidationError::ReverseAliasTooLong);
    }
    // Exact Mailx ParseReplyTo round-trip verification:
    // Mailx splits on the last/first delimiter after alias_local and replaces the first '=' with '@'.
    let encoded_target = reverse_local
        .strip_prefix(&format!("{alias_local}+"))
        .ok_or(ValidationError::InvalidEmail)?;
    let decoded_target = encoded_target.replacen('=', "@", 1);
    if !decoded_target.eq_ignore_ascii_case(&clean_target) {
        return Err(ValidationError::TargetLocalContainsEquals);
    }
    Ok(format!("{reverse_local}@{alias_domain}"))
}

/// Resolves wildcard prefixes (`*+suffix@domain` / `*.suffix@domain`), validates the reverse-alias
/// address, splits syntax-colored parts (`local_part`, `+encoded`, `@domain`), and formats optional
/// RFC 5322 `"From-Name" <address>` cleanly in Rust.
pub fn format_send_from_alias(
    alias_email: &str,
    is_wildcard: bool,
    wildcard_prefix: &str,
    target_email: &str,
    from_name: &str,
) -> Result<FormattedReverseAlias, ValidationError> {
    let effective_alias = if is_wildcard || alias_email.trim().starts_with('*') {
        let cleaned_prefix: String = wildcard_prefix
            .trim()
            .chars()
            .filter(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '_' | '-'))
            .collect();
        let trimmed_prefix = cleaned_prefix.trim_matches('.');
        if trimmed_prefix.is_empty() {
            return Err(ValidationError::WildcardAliasCannotSend);
        }
        let raw = alias_email.trim();
        if let Some(rest) = raw.strip_prefix('*') {
            format!("{trimmed_prefix}{rest}")
        } else {
            raw.to_string()
        }
    } else {
        alias_email.trim().to_string()
    };

    let address = build_send_from_alias_address(&effective_alias, target_email)?;
    let (effective_local, domain) = effective_alias
        .split_once('@')
        .ok_or(ValidationError::InvalidEmail)?;
    let (reverse_local, _) = address
        .split_once('@')
        .ok_or(ValidationError::InvalidEmail)?;
    let encoded_target = reverse_local
        .strip_prefix(effective_local)
        .unwrap_or("")
        .to_string();

    let clean_name: String = from_name
        .trim()
        .chars()
        .filter(|c| !c.is_control())
        .take(MAX_FROM_NAME_CHARS)
        .collect();
    let formatted_with_name = if clean_name.is_empty() {
        address.clone()
    } else {
        let escaped = clean_name.replace('\\', "\\\\").replace('"', "\\\"");
        format!("\"{escaped}\" <{address}>")
    };

    Ok(FormattedReverseAlias {
        address,
        local_part: effective_local.to_string(),
        encoded_target,
        domain: domain.to_string(),
        formatted_with_name,
    })
}

/// Validates a Mailx custom domain FQDN (lowercase ASCII hostname with >= 2 labels, max 253 chars).
pub fn validate_fqdn(raw: &str) -> Result<String, ValidationError> {
    let trimmed = raw
        .trim()
        .trim_start_matches('@')
        .trim_end_matches('.')
        .to_ascii_lowercase();
    if trimmed.is_empty()
        || trimmed.len() > 253
        || !trimmed.contains('.')
        || trimmed.contains("..")
        || trimmed.contains('/')
        || trimmed.contains('@')
        || trimmed.chars().any(char::is_whitespace)
    {
        return Err(ValidationError::InvalidDomainName);
    }
    let labels: Vec<&str> = trimmed.split('.').collect();
    if labels.len() < 2 {
        return Err(ValidationError::InvalidDomainName);
    }
    for label in &labels {
        if label.is_empty()
            || label.len() > 63
            || label.starts_with('-')
            || label.ends_with('-')
            || !label.chars().all(|c| c.is_ascii_alphanumeric() || c == '-')
        {
            return Err(ValidationError::InvalidDomainName);
        }
    }
    if let Some(tld) = labels.last()
        && tld.len() < 2
    {
        return Err(ValidationError::InvalidDomainName);
    }
    Ok(trimmed)
}

/// Normalizes and validates a Mailx blocklist entry (`email` or `domain`, matching `model/blocklist.go`).
pub fn normalize_and_validate_blocklist_entry(
    item_type: BlocklistType,
    raw: &str,
) -> Result<String, ValidationError> {
    match item_type {
        BlocklistType::Email => {
            let normalized = raw.trim().to_ascii_lowercase();
            if normalized.len() > 254 {
                return Err(ValidationError::InvalidEmail);
            }
            validate_email_basic(&normalized)
        }
        BlocklistType::Domain => validate_fqdn(raw),
    }
}

/// Strips characters rejected by `ivpn/mailx` server search validator (`^[-a-zA-Z0-9 ._+@]+$`).
pub fn sanitize_alias_search_for_server(query: &str) -> String {
    query
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | ' ' | '.' | '_' | '+' | '@'))
        .collect::<String>()
        .trim()
        .to_string()
}

/// Lossless local in-RAM search/filter/sort over cached aliases (Unicode/Turkish notes,
/// local tags, smart search operators `tag:`, `domain:`, `has:blocks`, `is:paused`, `is:pinned`,
/// `is:wildcard`, `is:disabled`, `is:custom` execute in <2 ms with zero server round-trips).
pub fn filter_aliases_locally(
    aliases: &[Alias],
    query: &str,
    filter: AliasFilter,
    sort: AliasSort,
    now: DateTime<Utc>,
) -> Vec<Alias> {
    let empty = std::collections::BTreeMap::new();
    filter_aliases_locally_with_labels(aliases, &empty, query, filter, sort, now)
}

pub fn filter_aliases_locally_with_labels(
    aliases: &[Alias],
    labels: &std::collections::BTreeMap<String, AliasLabel>,
    query: &str,
    filter: AliasFilter,
    sort: AliasSort,
    now: DateTime<Utc>,
) -> Vec<Alias> {
    let tokens: Vec<String> = query
        .split_whitespace()
        .map(|t| t.trim().to_lowercase())
        .filter(|t| !t.is_empty())
        .collect();

    let mut out: Vec<Alias> = aliases
        .iter()
        .filter(|a| match filter {
            AliasFilter::All => !a.is_deleted(),
            AliasFilter::Active => !a.is_deleted() && a.enabled && !a.is_paused_at(now),
            AliasFilter::Paused => !a.is_deleted() && a.is_paused_at(now),
            AliasFilter::Pinned => !a.is_deleted() && a.pinned,
            AliasFilter::Trash => a.is_deleted(),
        })
        .filter(|a| {
            if tokens.is_empty() {
                return true;
            }
            let (_, domain) = a.local_and_domain();
            let domain_lower = domain.to_lowercase();
            let name_lower = a.name.to_lowercase();
            let desc_lower = a.description.to_lowercase();
            let rcps_lower = a.recipients.to_lowercase();
            let from_lower = a.from_name.to_lowercase();
            let alias_tags = labels.get(&a.id);

            tokens.iter().all(|tok| {
                if let Some(tag_q) = tok.strip_prefix("tag:") {
                    if tag_q.is_empty() {
                        return alias_tags.is_some_and(|lbl| !lbl.tags.is_empty());
                    }
                    return alias_tags.is_some_and(|lbl| {
                        lbl.tags.iter().any(|t| t.to_lowercase().contains(tag_q))
                    });
                }
                if let Some(dom_q) = tok.strip_prefix("domain:") {
                    let dom_clean = dom_q.trim_start_matches('@');
                    if dom_clean.is_empty() {
                        return true;
                    }
                    return domain_lower.contains(dom_clean);
                }
                match tok.as_str() {
                    "has:blocks" => a.stats.blocks > 0,
                    "has:forwards" => a.stats.forwards > 0,
                    "is:paused" => a.is_paused_at(now),
                    "is:pinned" => a.pinned,
                    "is:wildcard" => a.wildcard,
                    "is:disabled" => !a.enabled,
                    "is:custom" => a.is_custom_domain,
                    _ => {
                        let tag_match = alias_tags.is_some_and(|lbl| {
                            lbl.tags
                                .iter()
                                .any(|t| t.to_lowercase().contains(tok.as_str()))
                        });
                        name_lower.contains(tok.as_str())
                            || desc_lower.contains(tok.as_str())
                            || rcps_lower.contains(tok.as_str())
                            || from_lower.contains(tok.as_str())
                            || tag_match
                    }
                }
            })
        })
        .cloned()
        .collect();

    out.sort_by(|a, b| {
        // Pinned aliases float to top outside Trash
        if filter != AliasFilter::Trash && a.pinned != b.pinned {
            return b.pinned.cmp(&a.pinned);
        }
        match sort {
            AliasSort::Newest => b
                .created_at
                .cmp(&a.created_at)
                .then_with(|| a.name.cmp(&b.name)),
            AliasSort::Oldest => a
                .created_at
                .cmp(&b.created_at)
                .then_with(|| a.name.cmp(&b.name)),
            AliasSort::NameAsc => a.name.cmp(&b.name),
            AliasSort::NameDesc => b.name.cmp(&a.name),
            AliasSort::MostActive => {
                let ta = a.stats.forwards + a.stats.blocks + a.stats.replies + a.stats.sends;
                let tb = b.stats.forwards + b.stats.blocks + b.stats.replies + b.stats.sends;
                tb.cmp(&ta).then_with(|| a.name.cmp(&b.name))
            }
        }
    });
    out
}

/// Returns true if a Mailx rule condition type is boolean (requires no match mode or values).
pub fn is_boolean_rule_condition(cond_type: &str) -> bool {
    matches!(
        cond_type,
        "is_mailing_list" | "has_attachments" | "alias_is_wildcard"
    )
}

/// Validates all `ivpn/mailx` rule limits before sending to server.
pub fn validate_rule_limits(
    draft: &RuleDraft,
    existing_rule_count: usize,
) -> Result<(), ValidationError> {
    if existing_rule_count >= MAX_RULES {
        return Err(ValidationError::RuleLimitExceeded(format!(
            "maximum {MAX_RULES} rules reached"
        )));
    }
    if draft.name.trim().is_empty() || draft.name.chars().count() > MAX_RULE_NAME_LEN {
        return Err(ValidationError::RuleLimitExceeded(format!(
            "rule name must be 1..={MAX_RULE_NAME_LEN} chars"
        )));
    }
    if !matches!(draft.operator.trim(), "AND" | "OR") {
        return Err(ValidationError::RuleLimitExceeded(
            "operator must be AND or OR".into(),
        ));
    }
    if !draft.forwards && !draft.replies && !draft.sends {
        return Err(ValidationError::RuleLimitExceeded(
            "enable at least one email direction (Forwards, Replies, or Sends)".into(),
        ));
    }
    if draft.conditions.is_empty() || draft.conditions.len() > MAX_RULE_CONDITIONS {
        return Err(ValidationError::RuleLimitExceeded(format!(
            "conditions must be 1..={MAX_RULE_CONDITIONS}"
        )));
    }
    if draft.actions.is_empty() || draft.actions.len() > MAX_RULE_ACTIONS {
        return Err(ValidationError::RuleLimitExceeded(format!(
            "actions must be 1..={MAX_RULE_ACTIONS}"
        )));
    }
    for cond in &draft.conditions {
        if is_boolean_rule_condition(&cond.cond_type) {
            continue;
        }
        if cond.values.is_empty() || cond.values.len() > MAX_RULE_CONDITION_VALUES {
            return Err(ValidationError::RuleLimitExceeded(format!(
                "condition values must be 1..={MAX_RULE_CONDITION_VALUES}"
            )));
        }
        for val in &cond.values {
            let trimmed = val.trim();
            if trimmed.is_empty() {
                return Err(ValidationError::RuleLimitExceeded(
                    "condition value cannot be empty".into(),
                ));
            }
            if trimmed.chars().count() > MAX_RULE_CONDITION_VALUE_LEN {
                return Err(ValidationError::RuleLimitExceeded(format!(
                    "condition value exceeds {MAX_RULE_CONDITION_VALUE_LEN} chars"
                )));
            }
            if matches!(cond.match_mode.as_str(), "regex" | "not_regex")
                && compile_rule_regex(trimmed).is_err()
            {
                return Err(ValidationError::RuleLimitExceeded(format!(
                    "invalid regular expression: {trimmed}"
                )));
            }
        }
    }
    for act in &draft.actions {
        let max_len = if act.action_type == "replace_subject" {
            MAX_RULE_SUBJECT_LEN
        } else {
            MAX_RULE_ACTION_VALUE_LEN
        };
        if matches!(
            act.action_type.as_str(),
            "replace_subject" | "set_display_name" | "forward_to"
        ) && act.value.trim().is_empty()
        {
            return Err(ValidationError::RuleLimitExceeded(format!(
                "action '{}' requires a value",
                act.action_type
            )));
        }
        if act.value.chars().count() > max_len {
            return Err(ValidationError::RuleLimitExceeded(format!(
                "action value exceeds {max_len} chars"
            )));
        }
    }
    Ok(())
}

/// Local dry-run rule conflict warnings mirroring `ivpn/mailx` `model/rule.go`.
pub fn check_rule_conflicts(draft: &RuleDraft) -> Vec<String> {
    let mut warnings = Vec::new();
    let has_block = draft.actions.iter().any(|a| a.action_type == "block");
    let block_conflicts = [
        "forward_to",
        "replace_subject",
        "set_display_name",
        "disable_encryption",
        "hide_banner",
        "show_banner",
        "remove_attachments",
    ];
    if has_block {
        for conflict in block_conflicts {
            if draft.actions.iter().any(|a| a.action_type == conflict) {
                warnings.push(format!(
                    "Conflict: 'block' overrides '{conflict}' in the same rule."
                ));
            }
        }
    }
    let has_hide = draft.actions.iter().any(|a| a.action_type == "hide_banner");
    let has_show = draft.actions.iter().any(|a| a.action_type == "show_banner");
    if has_hide && has_show {
        warnings.push("Conflict: 'hide_banner' and 'show_banner' cannot both be set.".into());
    }
    for cond in &draft.conditions {
        if matches!(
            cond.cond_type.as_str(),
            "sender_domain" | "sender_name" | "is_mailing_list"
        ) && (draft.replies || draft.sends)
        {
            warnings.push(format!(
                "Direction mismatch: condition '{}' only supports Forwards.",
                cond.cond_type
            ));
        }
        if cond.cond_type == "destination" && draft.forwards {
            warnings.push(
                "Direction mismatch: condition 'destination' only supports Replies and Sends."
                    .into(),
            );
        }
    }
    for act in &draft.actions {
        if matches!(
            act.action_type.as_str(),
            "blocklist_sender"
                | "blocklist_domain"
                | "forward_to"
                | "disable_encryption"
                | "hide_banner"
                | "show_banner"
                | "deactivate_alias"
                | "set_alias_description"
                | "remove_attachments"
        ) && (draft.replies || draft.sends)
        {
            warnings.push(format!(
                "Direction mismatch: action '{}' only supports Forwards.",
                act.action_type
            ));
        }
        if act.action_type == "replace_subject" && !act.value.contains("{subject}") {
            warnings.push(
                "Tip: 'replace_subject' does not include {subject}; the original subject will be completely replaced.".into(),
            );
        }
    }
    if !draft.forwards && !draft.replies && !draft.sends {
        warnings.push("Rule has no traffic direction enabled (forwards, replies, sends).".into());
    }
    warnings
}

/// Normalizes ASCII Perl shorthand classes (`\d`, `\s`, `\w`) and leading `(?i)` so
/// user rule regexes still compile and run cleanly in release builds where `regex`
/// disables Unicode tables (`default-features = false, features = ["std", "perf"]`).
fn normalize_ascii_rule_pattern(pattern: &str) -> (String, bool) {
    let mut rest = pattern;
    let mut case_insensitive = false;
    if let Some(stripped) = rest.strip_prefix("(?i)") {
        rest = stripped;
        case_insensitive = true;
    } else if let Some(stripped) = rest.strip_prefix("(?is)") {
        rest = stripped;
        case_insensitive = true;
    }

    let mut out = String::with_capacity(rest.len());
    let mut chars = rest.chars().peekable();
    let mut in_class = false;
    while let Some(ch) = chars.next() {
        if ch == '\\' {
            match chars.peek().copied() {
                Some('d') => {
                    chars.next();
                    out.push_str(if in_class { "0-9" } else { "[0-9]" });
                }
                Some('D') => {
                    chars.next();
                    out.push_str(if in_class { "^0-9" } else { "[^0-9]" });
                }
                Some('s') => {
                    chars.next();
                    out.push_str(if in_class { " \t\n\r" } else { "[ \t\n\r]" });
                }
                Some('S') => {
                    chars.next();
                    out.push_str(if in_class { "^ \t\n\r" } else { "[^ \t\n\r]" });
                }
                Some('w') => {
                    chars.next();
                    out.push_str(if in_class {
                        "0-9A-Za-z_"
                    } else {
                        "[0-9A-Za-z_]"
                    });
                }
                Some('W') => {
                    chars.next();
                    out.push_str(if in_class {
                        "^0-9A-Za-z_"
                    } else {
                        "[^0-9A-Za-z_]"
                    });
                }
                Some(next) => {
                    chars.next();
                    out.push('\\');
                    out.push(next);
                }
                None => out.push('\\'),
            }
        } else {
            if ch == '[' && !in_class {
                in_class = true;
            } else if ch == ']' && in_class {
                in_class = false;
            }
            out.push(ch);
        }
    }

    if case_insensitive {
        (out.to_ascii_lowercase(), true)
    } else {
        (out, false)
    }
}

fn compile_rule_regex(pattern: &str) -> Result<(Regex, bool), regex::Error> {
    if let Ok(re) = Regex::new(pattern) {
        return Ok((re, false));
    }
    let (normalized, ci) = normalize_ascii_rule_pattern(pattern);
    Regex::new(&normalized).map(|re| (re, ci))
}

fn eval_string_match(haystack: &str, match_mode: &str, values: &[String]) -> bool {
    let h_lower = haystack.to_ascii_lowercase();
    let (positive_mode, negated) = match match_mode {
        "is" => ("is", false),
        "is_not" => ("is", true),
        "contains" => ("contains", false),
        "not_contains" => ("contains", true),
        "starts_with" => ("starts_with", false),
        "not_starts_with" => ("starts_with", true),
        "ends_with" => ("ends_with", false),
        "not_ends_with" => ("ends_with", true),
        "regex" => ("regex", false),
        "not_regex" => ("regex", true),
        _ => ("contains", false),
    };
    let any_matched = values.iter().any(|raw| {
        let needle = raw.trim();
        let n_lower = needle.to_ascii_lowercase();
        match positive_mode {
            "is" => h_lower == n_lower,
            "contains" => h_lower.contains(&n_lower),
            "starts_with" => h_lower.starts_with(&n_lower),
            "ends_with" => h_lower.ends_with(&n_lower),
            "regex" => compile_rule_regex(needle)
                .map(|(re, ci)| {
                    if ci {
                        re.is_match(&h_lower)
                    } else {
                        re.is_match(haystack)
                    }
                })
                .unwrap_or(false),
            _ => false,
        }
    });
    if negated { !any_matched } else { any_matched }
}

fn eval_single_condition(cond: &RuleCondition, input: &RuleDryRunInput) -> bool {
    match cond.cond_type.as_str() {
        "sender" => eval_string_match(&input.sender, &cond.match_mode, &cond.values),
        "sender_domain" => {
            let domain = input
                .sender
                .rsplit_once('@')
                .map(|(_, d)| d)
                .unwrap_or(&input.sender);
            eval_string_match(domain, &cond.match_mode, &cond.values)
        }
        "sender_name" => eval_string_match(&input.sender_name, &cond.match_mode, &cond.values),
        "subject" => eval_string_match(&input.subject, &cond.match_mode, &cond.values),
        "alias" => eval_string_match(&input.alias, &cond.match_mode, &cond.values),
        "alias_description" => {
            eval_string_match(&input.alias_description, &cond.match_mode, &cond.values)
        }
        "destination" => eval_string_match(&input.destination, &cond.match_mode, &cond.values),
        "is_mailing_list" => input.is_mailing_list,
        "has_attachments" => input.has_attachments,
        "alias_is_wildcard" => input.alias_is_wildcard,
        _ => false,
    }
}

/// Simulates Mailx's ordered rule evaluation offline against a sample email.
pub fn evaluate_rules_dry_run(rules: &[Rule], input: &RuleDryRunInput) -> Vec<RuleDryRunMatch> {
    let mut results = Vec::new();
    let mut ordered: Vec<&Rule> = rules.iter().collect();
    ordered.sort_by_key(|r| r.order);

    for rule in ordered {
        if !rule.active {
            continue;
        }
        let dir_ok = match input.direction.as_str() {
            "reply" => rule.replies,
            "send" => rule.sends,
            _ => rule.forwards,
        };
        if !dir_ok {
            continue;
        }
        let matched = if rule.conditions.is_empty() {
            false
        } else if rule.operator.eq_ignore_ascii_case("OR") {
            rule.conditions
                .iter()
                .any(|c| eval_single_condition(c, input))
        } else {
            rule.conditions
                .iter()
                .all(|c| eval_single_condition(c, input))
        };

        let actions_summary: Vec<String> = rule
            .actions
            .iter()
            .map(|a| {
                if a.value.is_empty() {
                    a.action_type.clone()
                } else {
                    format!("{}: {}", a.action_type, a.value)
                }
            })
            .collect();

        let stopped = matched
            && rule
                .actions
                .iter()
                .any(|a| matches!(a.action_type.as_str(), "stop" | "block"));

        results.push(RuleDryRunMatch {
            rule_id: rule.id.clone(),
            rule_name: rule.name.clone(),
            matched,
            stopped_processing: stopped,
            actions_summary,
        });

        if stopped {
            break;
        }
    }
    results
}

fn decode_html_entities(raw: &str) -> String {
    raw.replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&hellip;", "…")
}

/// Strips HTML tags from Mailx announcement bodies safely without WebView.
pub fn sanitize_announcement_html(html: &str) -> String {
    static TAG_RE: OnceLock<Option<Regex>> = OnceLock::new();
    let re = TAG_RE.get_or_init(|| Regex::new(r"<[^>]+>").ok());
    let stripped = match re {
        Some(r) => r.replace_all(html, " ").into_owned(),
        None => html.to_string(),
    };
    decode_html_entities(&stripped)
        .split_whitespace()
        .collect::<Vec<_>>()
        .join(" ")
}

/// Parses a Mailx announcement into structured, XSS-free blocks (`Heading`, `Paragraph`, `Bullet`,
/// whitelisted `https://` `Link`), extracts trailing `- YYYY-MM-DD` dates into formatted pills,
/// and computes a deterministic stable ID for local read/unread persistence.
///
/// All regex patterns intentionally avoid Unicode Perl/case shorthands (`\s`, `\d`, `(?i)`) so
/// they compile identically in lean Android release builds (`regex` without `unicode-*` tables).
pub fn parse_announcement_notice(raw_title: &str, raw_html: &str, raw_link: &str) -> ParsedNotice {
    static DATE_SUFFIX_RE: OnceLock<Option<Regex>> = OnceLock::new();
    static BLOCK_TOKEN_RE: OnceLock<Option<Regex>> = OnceLock::new();
    static HREF_RE: OnceLock<Option<Regex>> = OnceLock::new();

    let clean_raw_title = raw_title.trim();
    let (title, date_label) = DATE_SUFFIX_RE
        .get_or_init(|| {
            Regex::new(r"^(.*?)[ \t\r\n]*[-–—][ \t\r\n]*([0-9]{4}-[0-9]{2}-[0-9]{2})[ \t\r\n]*$")
                .ok()
        })
        .as_ref()
        .and_then(|re| re.captures(clean_raw_title))
        .map(|caps| {
            let t = caps
                .get(1)
                .map(|m| m.as_str().trim())
                .unwrap_or(clean_raw_title);
            let iso = caps.get(2).map(|m| m.as_str()).unwrap_or("");
            let formatted = chrono::NaiveDate::parse_from_str(iso, "%Y-%m-%d")
                .map(|d| d.format("%b %-d, %Y").to_string())
                .unwrap_or_else(|_| iso.to_string());
            (t.to_string(), formatted)
        })
        .unwrap_or_else(|| (clean_raw_title.to_string(), String::new()));

    // Normalize line-breaking HTML tags into sentinel-delimited fragments for zero-XSS block parsing
    let normalized = raw_html
        .replace("\r\n", "\n")
        .replace("<br/>", "\n")
        .replace("<br />", "\n")
        .replace("<br>", "\n")
        .replace("<BR>", "\n");

    let token_re = BLOCK_TOKEN_RE.get_or_init(|| {
        Regex::new(
            r"(?s)<([hH][1-6]|[lL][iI]|[pP])(?:[ \t\r\n][^>]*)?>(.*?)</(?:[hH][1-6]|[lL][iI]|[pP])>|<[aA][ \t\r\n]+[^>]*[hH][rR][eE][fF]=['\x22]([^'\x22]+)['\x22][^>]*>(.*?)</[aA]>",
        )
        .ok()
    });
    let href_re = HREF_RE.get_or_init(|| {
        Regex::new(
            r"(?s)<[aA][ \t\r\n]+[^>]*[hH][rR][eE][fF]=['\x22]([^'\x22]+)['\x22][^>]*>(.*?)</[aA]>",
        )
        .ok()
    });

    let mut blocks: Vec<NoticeBlock> = Vec::new();
    if let Some(re) = token_re {
        for caps in re.captures_iter(&normalized) {
            if let Some(tag) = caps.get(1) {
                let tag_lower = tag.as_str().to_ascii_lowercase();
                let inner = caps.get(2).map(|m| m.as_str()).unwrap_or("");
                // Check if a paragraph starts with a standalone <strong>Heading</strong>
                let trimmed_inner = inner.trim();
                let trimmed_lower = trimmed_inner.to_ascii_lowercase();
                let text = sanitize_announcement_html(trimmed_inner);
                if text.is_empty() {
                    continue;
                }
                let kind = if tag_lower.starts_with('h') {
                    NoticeBlockKind::Heading
                } else if tag_lower == "li" {
                    NoticeBlockKind::Bullet
                } else if (trimmed_lower.starts_with("<strong>")
                    || trimmed_lower.starts_with("<b>"))
                    && (trimmed_lower.ends_with("</strong>") || trimmed_lower.ends_with("</b>"))
                    && text.chars().count() <= 80
                {
                    NoticeBlockKind::Heading
                } else {
                    NoticeBlockKind::Paragraph
                };
                blocks.push(NoticeBlock {
                    kind,
                    text,
                    url: String::new(),
                });
                // Also extract any embedded safe https:// links from inside the block
                if let Some(hre) = href_re {
                    for lcap in hre.captures_iter(inner) {
                        let href = lcap.get(1).map(|m| m.as_str()).unwrap_or("");
                        let label = lcap
                            .get(2)
                            .map(|m| sanitize_announcement_html(m.as_str()))
                            .unwrap_or_default();
                        if let Some(safe_url) = validate_https_link(href)
                            && !blocks.iter().any(|b| b.url == safe_url)
                        {
                            blocks.push(NoticeBlock {
                                kind: NoticeBlockKind::Link,
                                text: if label.is_empty() {
                                    safe_url.clone()
                                } else {
                                    label
                                },
                                url: safe_url,
                            });
                        }
                    }
                }
            } else if let Some(href) = caps.get(3)
                && let Some(safe_url) = validate_https_link(href.as_str())
            {
                let label = caps
                    .get(4)
                    .map(|m| sanitize_announcement_html(m.as_str()))
                    .unwrap_or_default();
                blocks.push(NoticeBlock {
                    kind: NoticeBlockKind::Link,
                    text: if label.is_empty() {
                        safe_url.clone()
                    } else {
                        label
                    },
                    url: safe_url,
                });
            }
        }
    }

    if blocks.is_empty() {
        // Fallback for plain-text or newline-separated notices
        for line in normalized.split('\n') {
            let clean = sanitize_announcement_html(line);
            if clean.is_empty() {
                continue;
            }
            if let Some(bullet) = clean
                .strip_prefix("- ")
                .or_else(|| clean.strip_prefix("• "))
                .or_else(|| clean.strip_prefix("* "))
            {
                blocks.push(NoticeBlock {
                    kind: NoticeBlockKind::Bullet,
                    text: bullet.trim().to_string(),
                    url: String::new(),
                });
            } else {
                blocks.push(NoticeBlock {
                    kind: NoticeBlockKind::Paragraph,
                    text: clean,
                    url: String::new(),
                });
            }
        }
    }

    let flat_text = sanitize_announcement_html(raw_html);
    let excerpt_source = blocks
        .iter()
        .find(|b| b.kind == NoticeBlockKind::Paragraph)
        .map(|b| b.text.as_str())
        .unwrap_or(flat_text.as_str());
    let excerpt = if excerpt_source.chars().count() > 140 {
        let mut s: String = excerpt_source.chars().take(137).collect();
        s.push('…');
        s
    } else {
        excerpt_source.to_string()
    };

    let lower_combined = format!("{} {}", title.to_lowercase(), flat_text.to_lowercase());
    let category = if lower_combined.contains("outage")
        || lower_combined.contains("maintenance")
        || lower_combined.contains("downtime")
    {
        "Maintenance"
    } else if lower_combined.contains("security")
        || lower_combined.contains("privacy")
        || lower_combined.contains("tracker")
        || lower_combined.contains("pgp")
    {
        "Privacy & Security"
    } else if lower_combined.contains("major")
        || lower_combined.contains("release")
        || lower_combined.contains("v1.")
        || lower_combined.contains("update")
    {
        "Major Update"
    } else {
        "Feature"
    }
    .to_string();

    let safe_link = validate_https_link(raw_link).unwrap_or_default();
    let id = format!(
        "{}|{}",
        title.to_ascii_lowercase(),
        date_label.to_ascii_lowercase()
    );

    ParsedNotice {
        id,
        title,
        date_label,
        category,
        excerpt,
        blocks,
        link: safe_link,
    }
}

/// Computes local subscription expiry countdown, urgency, and `14d & 3d` local reminder triggers.
pub fn summarize_subscription(sub: &Subscription, now: DateTime<Utc>) -> SubscriptionSummary {
    let plan_label = match (sub.sub_type.trim(), sub.tier.trim()) {
        (t, tier) if !t.is_empty() && !tier.is_empty() => {
            format!("{} · {}", t.to_uppercase(), tier)
        }
        (t, _) if !t.is_empty() => t.to_uppercase(),
        (_, tier) if !tier.is_empty() => tier.to_string(),
        _ => "Mailx Plan".to_string(),
    };

    let formatted_expiry = sub
        .active_until
        .map(|dt| dt.format("%b %-d, %Y").to_string())
        .unwrap_or_else(|| "No expiry set".to_string());

    let days_remaining = sub
        .active_until
        .map(|dt| (dt - now).num_days())
        .unwrap_or(0);

    let (urgency, status_label) = if sub.terminated {
        (SubscriptionUrgency::Terminated, "Terminated".to_string())
    } else if sub.outage {
        (SubscriptionUrgency::Outage, "Service Outage".to_string())
    } else if let Some(until) = sub.active_until {
        if until <= now {
            (SubscriptionUrgency::Expired, "Expired".to_string())
        } else if days_remaining <= 7 {
            (
                SubscriptionUrgency::Critical7d,
                format!("{days_remaining}d left"),
            )
        } else if days_remaining <= 30 {
            (
                SubscriptionUrgency::Warning30d,
                format!("{days_remaining}d left"),
            )
        } else {
            (
                SubscriptionUrgency::Normal,
                format!("{days_remaining}d left"),
            )
        }
    } else if !sub.status.trim().is_empty() {
        (SubscriptionUrgency::Normal, sub.status.trim().to_string())
    } else {
        (SubscriptionUrgency::Normal, "Active".to_string())
    };

    let has_active_expiry = !sub.terminated && sub.active_until.is_some();
    let should_warn_3d = has_active_expiry && (0..=3).contains(&days_remaining);
    let should_warn_14d = has_active_expiry && (4..=14).contains(&days_remaining);

    SubscriptionSummary {
        plan_label,
        status_label,
        formatted_expiry,
        days_remaining,
        urgency,
        should_warn_14d,
        should_warn_3d,
    }
}

/// Plain-English offline SMTP bounce & Mailx delivery log diagnoser (zero network calls).
pub fn diagnose_smtp_bounce(log_type: &str, status: &str, message: &str) -> SmtpBounceDiagnosis {
    let combined = format!(
        "{} {} {}",
        log_type.to_ascii_lowercase(),
        status.to_ascii_lowercase(),
        message.to_ascii_lowercase()
    );

    if combined.contains("paused_alias") {
        return SmtpBounceDiagnosis {
            code: "PAUSED".into(),
            title: "Alias is paused".into(),
            plain_summary: "Mailx temporarily rejected this message because the alias is paused."
                .into(),
            suggested_action: "Resume Alias".into(),
        };
    }
    if combined.contains("disabled_alias") {
        return SmtpBounceDiagnosis {
            code: "DISABLED".into(),
            title: "Alias is turned off".into(),
            plain_summary: "Forwarding is turned off for this alias.".into(),
            suggested_action: "Enable Alias".into(),
        };
    }
    if combined.contains("blocked_sender") || combined.contains("blocked_by_rule") {
        return SmtpBounceDiagnosis {
            code: "BLOCKED".into(),
            title: "Stopped by your shield".into(),
            plain_summary: "Blocked automatically by your blocklist or an active automation rule."
                .into(),
            suggested_action: "Review Rules".into(),
        };
    }
    if combined.contains("disabled_domain") {
        return SmtpBounceDiagnosis {
            code: "DOMAIN".into(),
            title: "Custom domain disabled".into(),
            plain_summary: "Mail cannot be delivered while this custom domain is disabled.".into(),
            suggested_action: "Check Domain".into(),
        };
    }
    if combined.contains("inactive_subscription") {
        return SmtpBounceDiagnosis {
            code: "PLAN".into(),
            title: "Subscription inactive".into(),
            plain_summary: "Renew your Mailx subscription to restore forwarding.".into(),
            suggested_action: "Open mailx.net".into(),
        };
    }
    if combined.contains("no_recipients") {
        return SmtpBounceDiagnosis {
            code: "NO_RCPT".into(),
            title: "No active recipient".into(),
            plain_summary: "This alias has no verified forwarding inbox assigned.".into(),
            suggested_action: "Assign Recipient".into(),
        };
    }
    if combined.contains("pgp") || combined.contains("openpgp") || combined.contains("encrypt") {
        return SmtpBounceDiagnosis {
            code: "PGP".into(),
            title: "OpenPGP encryption failed".into(),
            plain_summary:
                "Mailx could not encrypt this message with the recipient's stored public key."
                    .into(),
            suggested_action: "Check PGP Key".into(),
        };
    }
    if combined.contains("452")
        || combined.contains("4.2.2")
        || combined.contains("quota")
        || combined.contains("mailbox full")
    {
        return SmtpBounceDiagnosis {
            code: "452 4.2.2".into(),
            title: "Destination inbox is full".into(),
            plain_summary:
                "Your real email provider rejected delivery because the mailbox is out of storage."
                    .into(),
            suggested_action: "Free Inbox Space".into(),
        };
    }
    if combined.contains("550")
        || combined.contains("5.1.1")
        || combined.contains("user unknown")
        || combined.contains("does not exist")
    {
        return SmtpBounceDiagnosis {
            code: "550 5.1.1".into(),
            title: "Recipient address rejected".into(),
            plain_summary:
                "The destination mail server says this mailbox does not exist or blocked delivery."
                    .into(),
            suggested_action: "Verify Recipient".into(),
        };
    }
    if combined.contains("421")
        || combined.contains("rate")
        || combined.contains("too many")
        || combined.contains("deferred")
    {
        return SmtpBounceDiagnosis {
            code: "421".into(),
            title: "Temporarily rate-limited".into(),
            plain_summary:
                "The destination server asked Mailx to slow down and will retry automatically."
                    .into(),
            suggested_action: "Wait for Retry".into(),
        };
    }
    if combined.contains("552") || combined.contains("too large") || combined.contains("size limit")
    {
        return SmtpBounceDiagnosis {
            code: "552".into(),
            title: "Message exceeds size limit".into(),
            plain_summary:
                "The email or its attachments were too large for the destination provider.".into(),
            suggested_action: "Inspect Raw Log".into(),
        };
    }
    if combined.contains("554") || combined.contains("spam") || combined.contains("rejected") {
        return SmtpBounceDiagnosis {
            code: "554".into(),
            title: "Rejected by destination filter".into(),
            plain_summary:
                "Your real mail provider's spam or policy filter refused this forwarded email."
                    .into(),
            suggested_action: "Block Sender".into(),
        };
    }

    SmtpBounceDiagnosis {
        code: if status.trim().is_empty() {
            "SMTP".into()
        } else {
            status.trim().to_string()
        },
        title: "Delivery issue logged".into(),
        plain_summary: if message.trim().is_empty() {
            "Mailx recorded a forwarding or bounce error for this message.".into()
        } else {
            message.trim().chars().take(120).collect()
        },
        suggested_action: "Inspect Raw Log".into(),
    }
}

/// Pure offline Alias Hygiene Audit: highlights Spam Magnets, Dormant aliases, Custom Domain
/// DNS/disabled issues, and verified Recipients without OpenPGP encryption.
pub fn run_offline_hygiene_audit(
    aliases: &[Alias],
    domains: &[CustomDomain],
    recipients: &[Recipient],
    now: DateTime<Utc>,
) -> HygieneAuditReport {
    let mut spam_magnets: Vec<HygieneIssue> = aliases
        .iter()
        .filter(|a| {
            !a.is_deleted()
                && a.stats.blocks >= 5
                && (a.stats.blocks >= a.stats.forwards || a.stats.blocks >= 15)
        })
        .map(|a| HygieneIssue {
            kind: HygieneIssueKind::SpamMagnet,
            target_id: a.id.clone(),
            title: if a.description.trim().is_empty() {
                a.name.clone()
            } else {
                a.description.trim().to_string()
            },
            detail: format!(
                "{} blocked · {} forwarded ({})",
                a.stats.blocks, a.stats.forwards, a.name
            ),
            count: a.stats.blocks,
        })
        .collect();
    spam_magnets.sort_by(|a, b| b.count.cmp(&a.count).then_with(|| a.title.cmp(&b.title)));
    spam_magnets.truncate(8);

    let dormant_cutoff = now - chrono::Duration::days(14);
    let mut dormant_aliases: Vec<HygieneIssue> = aliases
        .iter()
        .filter(|a| {
            !a.is_deleted()
                && a.enabled
                && !a.wildcard
                && a.stats.forwards == 0
                && a.stats.blocks == 0
                && a.stats.replies == 0
                && a.stats.sends == 0
                && a.created_at.is_none_or(|c| c <= dormant_cutoff)
        })
        .map(|a| {
            let age_days = a
                .created_at
                .map(|c| (now - c).num_days().max(0))
                .unwrap_or(0);
            HygieneIssue {
                kind: HygieneIssueKind::Dormant,
                target_id: a.id.clone(),
                title: if a.description.trim().is_empty() {
                    a.name.clone()
                } else {
                    a.description.trim().to_string()
                },
                detail: if age_days > 0 {
                    format!("No activity in {age_days}d · {}", a.name)
                } else {
                    format!("Zero traffic recorded · {}", a.name)
                },
                count: age_days,
            }
        })
        .collect();
    dormant_aliases.sort_by(|a, b| b.count.cmp(&a.count).then_with(|| a.title.cmp(&b.title)));
    dormant_aliases.truncate(8);

    let mut domain_issues: Vec<HygieneIssue> = domains
        .iter()
        .filter(|d| d.health() != DomainHealth::FullyVerified)
        .map(|d| {
            let reason = match d.health() {
                DomainHealth::Disabled => "Domain disabled — forwarding stopped",
                DomainHealth::OwnerMissing => "TXT ownership record not verified",
                DomainHealth::MxMissing => "MX receive records missing",
                DomainHealth::SendMissing => "SPF/DKIM send records incomplete",
                DomainHealth::FullyVerified => "Verified",
            };
            HygieneIssue {
                kind: HygieneIssueKind::DomainIssue,
                target_id: d.id.clone(),
                title: d.name.clone(),
                detail: reason.to_string(),
                count: 1,
            }
        })
        .collect();
    for a in aliases
        .iter()
        .filter(|a| !a.is_deleted() && a.is_domain_issue())
    {
        let (_, dom) = a.local_and_domain();
        if !domain_issues
            .iter()
            .any(|d| d.title.eq_ignore_ascii_case(dom))
        {
            domain_issues.push(HygieneIssue {
                kind: HygieneIssueKind::DomainIssue,
                target_id: a.id.clone(),
                title: dom.to_string(),
                detail: format!("Custom domain unverified or disabled ({})", a.name),
                count: 1,
            });
        }
    }

    let recipients_without_pgp: Vec<HygieneIssue> = recipients
        .iter()
        .filter(|r| r.is_active && (r.pgp_key.trim().is_empty() || !r.pgp_enabled))
        .map(|r| HygieneIssue {
            kind: HygieneIssueKind::RecipientNoPgp,
            target_id: r.id.clone(),
            title: r.email.clone(),
            detail: if r.pgp_key.trim().is_empty() {
                "No OpenPGP public key configured".to_string()
            } else {
                "PGP key stored, but encryption is turned off".to_string()
            },
            count: 1,
        })
        .collect();

    let total_issues = u32::try_from(
        spam_magnets.len()
            + dormant_aliases.len()
            + domain_issues.len()
            + recipients_without_pgp.len(),
    )
    .unwrap_or(u32::MAX);

    HygieneAuditReport {
        total_issues,
        spam_magnets,
        dormant_aliases,
        domain_issues,
        recipients_without_pgp,
    }
}

/// Whitelists strictly `https://` announcement links.
pub fn validate_https_link(raw: &str) -> Option<String> {
    let trimmed = raw.trim();
    let parsed = Url::parse(trimmed).ok()?;
    if parsed.scheme() == "https" && parsed.host_str().is_some() {
        Some(parsed.to_string())
    } else {
        None
    }
}

/// Defends CSV export cells against spreadsheet formula injection (`=`, `+`, `-`, `@`, `\t`, `\r`).
pub fn sanitize_csv_cell(cell: &str) -> String {
    let cleaned = cell.trim_start_matches('\u{FEFF}');
    if cleaned.starts_with(['=', '+', '-', '@', '\t', '\r']) {
        format!("'{cleaned}")
    } else {
        cleaned.to_string()
    }
}

/// Parses an RFC 4180 CSV document, sanitizes every cell against spreadsheet formula injection,
/// and re-encodes it safely while preserving quoted fields and commas.
pub fn sanitize_csv_export(raw_csv: &str) -> String {
    let input = raw_csv.trim_start_matches('\u{FEFF}');
    if input.is_empty() {
        return String::new();
    }

    let mut rows: Vec<Vec<String>> = Vec::new();
    let mut current_row: Vec<String> = Vec::new();
    let mut current_cell = String::new();
    let mut in_quotes = false;
    let mut chars = input.chars().peekable();

    while let Some(ch) = chars.next() {
        if in_quotes {
            if ch == '"' {
                if chars.peek() == Some(&'"') {
                    let _ = chars.next();
                    current_cell.push('"');
                } else {
                    in_quotes = false;
                }
            } else {
                current_cell.push(ch);
            }
        } else {
            match ch {
                '"' if current_cell.is_empty() => {
                    in_quotes = true;
                }
                ',' => {
                    current_row.push(std::mem::take(&mut current_cell));
                }
                '\r' => {
                    if chars.peek() == Some(&'\n') {
                        let _ = chars.next();
                    }
                    current_row.push(std::mem::take(&mut current_cell));
                    rows.push(std::mem::take(&mut current_row));
                }
                '\n' => {
                    current_row.push(std::mem::take(&mut current_cell));
                    rows.push(std::mem::take(&mut current_row));
                }
                other => current_cell.push(other),
            }
        }
    }

    if !current_cell.is_empty() || !current_row.is_empty() {
        current_row.push(current_cell);
        rows.push(current_row);
    }

    let mut out = String::with_capacity(input.len() + 32);
    for row in rows {
        if row.len() == 1 && row[0].is_empty() {
            continue;
        }
        for (idx, cell) in row.iter().enumerate() {
            if idx > 0 {
                out.push(',');
            }
            let safe = sanitize_csv_cell(cell);
            let needs_quotes = safe.contains([',', '"', '\n', '\r']);
            if needs_quotes {
                out.push('"');
                for c in safe.chars() {
                    if c == '"' {
                        out.push('"');
                    }
                    out.push(c);
                }
                out.push('"');
            } else {
                out.push_str(&safe);
            }
        }
        out.push('\n');
    }
    out
}

/// Compares two SemVer strings (optional leading `v`) and returns true strictly when `latest > current`.
pub fn is_newer_semver(current: &str, latest: &str) -> bool {
    let Some((cur_core, cur_pre)) = parse_semver_parts(current) else {
        return false;
    };
    let Some((lat_core, lat_pre)) = parse_semver_parts(latest) else {
        return false;
    };
    if lat_core != cur_core {
        return lat_core > cur_core;
    }
    cur_pre && !lat_pre
}

fn parse_semver_parts(raw: &str) -> Option<((u64, u64, u64), bool)> {
    let trimmed = raw.trim().trim_start_matches(['v', 'V']);
    let without_build = trimmed.split('+').next().unwrap_or(trimmed);
    let (core, has_prerelease) = match without_build.split_once('-') {
        Some((c, _)) => (c, true),
        None => (without_build, false),
    };
    let mut parts = core.split('.');
    let major = parts.next()?.parse::<u64>().ok()?;
    let minor = parts.next().unwrap_or("0").parse::<u64>().ok()?;
    let patch = parts.next().unwrap_or("0").parse::<u64>().ok()?;
    Some(((major, minor, patch), has_prerelease))
}

/// Offline decoder for Mailx's `https://mailx.net/trackers-report#<base64url>` fragment links
/// (`app/src/lib/trackersReport.ts`). Never performs any network request.
pub fn decode_trackers_report(raw: &str) -> Result<TrackersReport, ValidationError> {
    const MAX_REPORT_INPUT_BYTES: usize = 64 * 1024;
    let trimmed = raw.trim();
    if trimmed.is_empty() || trimmed.len() > MAX_REPORT_INPUT_BYTES {
        return Err(ValidationError::InvalidTrackersReport);
    }

    let fragment =
        extract_trackers_report_fragment(trimmed).ok_or(ValidationError::InvalidTrackersReport)?;
    let decoded_bytes = decode_base64url(fragment).ok_or(ValidationError::InvalidTrackersReport)?;
    let decoded_text =
        String::from_utf8(decoded_bytes).map_err(|_| ValidationError::InvalidTrackersReport)?;

    let value: serde_json::Value =
        serde_json::from_str(&decoded_text).map_err(|_| ValidationError::InvalidTrackersReport)?;
    let obj = value
        .as_object()
        .ok_or(ValidationError::InvalidTrackersReport)?;
    let n_u64 = obj
        .get("n")
        .and_then(|v| v.as_u64())
        .ok_or(ValidationError::InvalidTrackersReport)?;
    let list = obj
        .get("t")
        .and_then(|v| v.as_array())
        .ok_or(ValidationError::InvalidTrackersReport)?;

    let mut trackers = Vec::with_capacity(list.len().min(256));
    for item in list {
        let Some(map) = item.as_object() else {
            continue;
        };
        let domain = map
            .get("d")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .trim()
            .to_string();
        let element = map
            .get("e")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .trim()
            .to_string();
        let reason = map
            .get("r")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .trim()
            .to_string();
        let element_label = match element.as_str() {
            "img" => "Image".to_string(),
            "srcset" => "Image srcset".to_string(),
            "background" => "Background image".to_string(),
            "link" => "Prefetch link".to_string(),
            "" => "Unknown element".to_string(),
            other => other.to_string(),
        };
        let reason_label = match reason.as_str() {
            "domain" => "Known tracker domain".to_string(),
            "tiny" => "Tiny image".to_string(),
            "hidden" => "Hidden image".to_string(),
            "pattern" => "Tracking URL pattern".to_string(),
            "" => "Tracker detected".to_string(),
            other => other.to_string(),
        };
        trackers.push(RemovedTracker {
            domain: if domain.is_empty() {
                "Unknown".to_string()
            } else {
                domain
            },
            element,
            element_label,
            reason,
            reason_label,
        });
    }

    let reported_n = u32::try_from(n_u64).unwrap_or(u32::MAX);
    let list_len = u32::try_from(trackers.len()).unwrap_or(u32::MAX);
    Ok(TrackersReport {
        total: reported_n.max(list_len),
        trackers,
    })
}

fn extract_trackers_report_fragment(input: &str) -> Option<&str> {
    // Handle shared text containing a full URL such as "View report: https://mailx.net/trackers-report#eyJ..."
    if let Some(hash_idx) = input.find('#') {
        let after_hash = &input[hash_idx + 1..];
        let token = after_hash
            .split(|c: char| c.is_whitespace() || matches!(c, ')' | ']' | '>' | '"' | '\''))
            .next()
            .unwrap_or("");
        if !token.is_empty() {
            return Some(token);
        }
        return None;
    }
    let token = input.trim();
    if token.is_empty() || token.chars().any(char::is_whitespace) {
        return None;
    }
    Some(token)
}

fn decode_base64url(input: &str) -> Option<Vec<u8>> {
    let clean = input.trim_end_matches('=');
    if clean.is_empty() || clean.len() % 4 == 1 {
        return None;
    }
    let mut out = Vec::with_capacity((clean.len() * 3) / 4);
    let mut buf: u32 = 0;
    let mut bits: u8 = 0;
    for b in clean.bytes() {
        let val: u32 = match b {
            b'A'..=b'Z' => u32::from(b - b'A'),
            b'a'..=b'z' => u32::from(b - b'a' + 26),
            b'0'..=b'9' => u32::from(b - b'0' + 52),
            b'-' | b'+' => 62,
            b'_' | b'/' => 63,
            _ => return None,
        };
        buf = (buf << 6) | val;
        bits += 6;
        if bits >= 8 {
            bits -= 8;
            out.push(((buf >> bits) & 0xFF) as u8);
        }
    }
    Some(out)
}

/// Builds an encrypted-vault baseline map of `alias_id -> (forwards, blocks)`.
pub fn build_activity_baseline(
    aliases: &[Alias],
) -> std::collections::HashMap<String, AliasActivityBaselineEntry> {
    aliases
        .iter()
        .map(|a| {
            (
                a.id.clone(),
                AliasActivityBaselineEntry {
                    forwards: a.stats.forwards,
                    blocks: a.stats.blocks,
                },
            )
        })
        .collect()
}

/// Computes newly forwarded/blocked email deltas per alias between the stored vault baseline
/// and the latest Mailx server response. First run seeds the baseline cleanly without spamming.
pub fn compute_alias_activity_delta(
    aliases: &[Alias],
    previous: Option<&std::collections::HashMap<String, AliasActivityBaselineEntry>>,
    prefs: &AlertPreferences,
    hide_details: bool,
) -> (
    ActivityPollOutcome,
    std::collections::HashMap<String, AliasActivityBaselineEntry>,
) {
    let next_baseline = build_activity_baseline(aliases);
    let checked_aliases = u32::try_from(aliases.len()).unwrap_or(u32::MAX);

    let Some(prev_map) = previous else {
        return (
            ActivityPollOutcome {
                baseline_initialized: true,
                events: Vec::new(),
                checked_aliases,
                hide_details,
            },
            next_baseline,
        );
    };

    let mut events = Vec::new();
    for alias in aliases {
        if alias.is_deleted() {
            continue;
        }
        if prefs.pinned_only && !alias.pinned {
            continue;
        }

        let (prev_forwards, prev_blocks) = match prev_map.get(&alias.id) {
            Some(entry) => (entry.forwards, entry.blocks),
            None => {
                // Brand-new inbound wildcard-spawned alias with immediate traffic counts as new activity
                if alias.origin == crate::models::AliasOrigin::Inbound {
                    (0, 0)
                } else {
                    continue;
                }
            }
        };

        let new_forwards = if prefs.notify_forwards {
            (alias.stats.forwards - prev_forwards).max(0)
        } else {
            0
        };
        let raw_blocks = (alias.stats.blocks - prev_blocks).max(0);
        let new_blocks = if prefs.notify_blocks {
            if prefs.spam_burst_only && raw_blocks < 5 {
                0
            } else {
                raw_blocks
            }
        } else {
            0
        };

        if new_forwards > 0 || new_blocks > 0 {
            events.push(AliasActivityEvent {
                alias_id: alias.id.clone(),
                alias_email: alias.name.clone(),
                alias_note: alias.description.clone(),
                new_forwards,
                new_blocks,
            });
        }
    }

    events.sort_by(|a, b| {
        (b.new_forwards + b.new_blocks)
            .cmp(&(a.new_forwards + a.new_blocks))
            .then_with(|| a.alias_email.cmp(&b.alias_email))
    });

    (
        ActivityPollOutcome {
            baseline_initialized: false,
            events,
            checked_aliases,
            hide_details,
        },
        next_baseline,
    )
}

/// Masks the local part of an alias email for shoulder-surfing-safe home-screen widget display
/// while preserving enough prefix + domain context to recognize the alias at a glance.
pub fn mask_alias_email(email: &str) -> String {
    let trimmed = email.trim();
    let Some((local, domain)) = trimmed.split_once('@') else {
        return trimmed.to_string();
    };
    if local.is_empty() || domain.is_empty() {
        return trimmed.to_string();
    }
    let char_count = local.chars().count();
    let keep = if char_count <= 2 {
        char_count
    } else if char_count <= 6 {
        2
    } else {
        4
    };
    let prefix: String = local.chars().take(keep).collect();
    format!("{prefix}***@{domain}")
}

/// Sanitizes an on-device alias label (`color_index` clamped to `0..=8`, up to 3 deduplicated
/// compact tag chips <= 20 chars each, stripped of control characters).
pub fn sanitize_alias_label(color_index: u8, raw_tags: &[String]) -> AliasLabel {
    let clamped_color = if color_index <= MAX_LOCAL_LABEL_COLOR {
        color_index
    } else {
        0
    };
    let mut tags: Vec<String> = Vec::new();
    for raw in raw_tags {
        let cleaned: String = raw
            .trim()
            .chars()
            .filter(|c| !c.is_control())
            .take(MAX_LOCAL_TAG_LEN)
            .collect();
        let cleaned = cleaned.trim().to_string();
        if cleaned.is_empty() {
            continue;
        }
        if !tags
            .iter()
            .any(|existing| existing.eq_ignore_ascii_case(&cleaned))
        {
            tags.push(cleaned);
            if tags.len() >= MAX_LOCAL_LABEL_TAGS {
                break;
            }
        }
    }
    AliasLabel {
        color_index: clamped_color,
        tags,
    }
}

/// Zero-telemetry redactor for local diagnostic entries: strips email addresses,
/// explicit cookie/credential assignments (`authn=`, `token=`, etc.), URL query
/// parameters, and token-like opaque secrets (>= 24 chars) before storing.
pub fn redact_diagnostic_text(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    for (idx, word) in raw.split_whitespace().enumerate() {
        if idx > 0 {
            out.push(' ');
        }
        let lower = word.to_ascii_lowercase();
        let is_labeled_secret = lower.starts_with("authn=")
            || lower.starts_with("authntemp=")
            || lower.starts_with("token=")
            || lower.starts_with("password=")
            || lower.starts_with("secret=")
            || lower.starts_with("bearer=")
            || lower.starts_with("authorization:");
        let cleaned = if word.contains('@') && word.len() > 3 {
            "[REDACTED_EMAIL]".to_string()
        } else if is_labeled_secret {
            "[REDACTED_TOKEN]".to_string()
        } else if let Some((base, _query)) = word.split_once('?') {
            if base.starts_with("http://") || base.starts_with("https://") {
                format!("{base}?[REDACTED]")
            } else {
                word.to_string()
            }
        } else if word.len() >= 24
            && word.chars().all(|c| {
                c.is_ascii_alphanumeric() || matches!(c, '_' | '-' | '.' | '=' | '+' | '/')
            })
            && word.chars().any(|c| c.is_ascii_digit())
            && word.chars().any(|c| c.is_ascii_alphabetic())
        {
            "[REDACTED_TOKEN]".to_string()
        } else {
            word.to_string()
        };
        out.push_str(&cleaned);
    }
    out.chars().take(240).collect()
}

#[cfg(test)]
#[allow(clippy::expect_used)]
mod tests {
    use super::*;
    use crate::models::{PauseUnit, RuleAction, RuleCondition};
    use proptest::prelude::*;

    #[test]
    fn mask_alias_email_preserves_domain_and_hides_unique_suffix() {
        assert_eq!(
            mask_alias_email("artful.major43@mailx.net"),
            "artf***@mailx.net"
        );
        assert_eq!(mask_alias_email("shop@mailx.net"), "sh***@mailx.net");
        assert_eq!(mask_alias_email("ab@mailx.net"), "ab***@mailx.net");
        assert_eq!(
            mask_alias_email("*+shop1234@mailx.net"),
            "*+sh***@mailx.net"
        );
        assert_eq!(mask_alias_email("plain"), "plain");
    }

    #[test]
    fn reverse_alias_rejects_equals_in_target_local_and_over_64_bytes() {
        assert_eq!(
            build_send_from_alias_address("shop@mailx.net", "SRS0=abc=def@example.com"),
            Err(ValidationError::TargetLocalContainsEquals)
        );
        assert_eq!(
            build_send_from_alias_address("shop@mailx.net", "unsub=token@list.example.com"),
            Err(ValidationError::TargetLocalContainsEquals)
        );
        let long_target = "very.long.recipient.local.name.exceeding@subdomain.example.org";
        assert_eq!(
            build_send_from_alias_address("misty.pine42@mailx.net", long_target),
            Err(ValidationError::ReverseAliasTooLong)
        );
    }

    #[test]
    fn diagnostic_redactor_strips_emails_tokens_and_url_queries() {
        let sample = "Auth failed for user@example.com on https://api.mailx.net/v1/aliases?token=secret123 with key abcdef1234567890ABCDEF123456";
        let redacted = redact_diagnostic_text(sample);
        assert!(!redacted.contains("user@example.com"));
        assert!(!redacted.contains("secret123"));
        assert!(!redacted.contains("abcdef1234567890ABCDEF123456"));
        assert!(redacted.contains("[REDACTED_EMAIL]"));
        assert!(redacted.contains("https://api.mailx.net/v1/aliases?[REDACTED]"));
        assert!(redacted.contains("[REDACTED_TOKEN]"));
    }

    #[test]
    fn sanitize_alias_label_clamps_color_and_deduplicates_tags() {
        let lbl = sanitize_alias_label(
            99,
            &[
                " Finance ".into(),
                "finance".into(),
                "Shopping".into(),
                "Work".into(),
                "ExtraIgnored".into(),
            ],
        );
        assert_eq!(lbl.color_index, 0);
        assert_eq!(lbl.tags, vec!["Finance", "Shopping", "Work"]);
    }

    #[test]
    fn alias_activity_delta_seeds_once_then_detects_forwards_blocks_and_inbound_wildcards() {
        let a1: Alias = serde_json::from_str(
            r#"{"id":"1","name":"nythe@mailx.net","description":"Main","pinned":true,"stats":{"forwards":5,"blocks":1}}"#,
        )
        .expect("alias 1");
        let a2: Alias = serde_json::from_str(
            r#"{"id":"2","name":"shop@mailx.net","pinned":false,"stats":{"forwards":2,"blocks":0}}"#,
        )
        .expect("alias 2");
        let prefs = AlertPreferences {
            enabled: true,
            ..AlertPreferences::default()
        };

        // First poll seeds baseline with 0 alerts
        let (init_out, baseline) =
            compute_alias_activity_delta(&[a1.clone(), a2.clone()], None, &prefs, false);
        assert!(init_out.baseline_initialized);
        assert!(init_out.events.is_empty());

        // Second poll: a1 gets +1 forward, a2 gets +2 blocks, a3 auto-created via wildcard with +1 forward
        let mut a1_next = a1;
        a1_next.stats.forwards = 6;
        let mut a2_next = a2;
        a2_next.stats.blocks = 2;
        let a3_inbound: Alias = serde_json::from_str(
            r#"{"id":"3","name":"wc.tag@mailx.net","origin":1,"pinned":false,"stats":{"forwards":1,"blocks":0}}"#,
        )
        .expect("inbound alias");

        let (out, _) = compute_alias_activity_delta(
            &[a1_next.clone(), a2_next.clone(), a3_inbound.clone()],
            Some(&baseline),
            &prefs,
            false,
        );
        assert!(!out.baseline_initialized);
        assert_eq!(out.events.len(), 3);
        assert_eq!(out.events[0].alias_email, "shop@mailx.net");
        assert_eq!(out.events[0].new_blocks, 2);
        assert!(
            out.events
                .iter()
                .any(|e| e.alias_email == "nythe@mailx.net" && e.new_forwards == 1)
        );
        assert!(
            out.events
                .iter()
                .any(|e| e.alias_email == "wc.tag@mailx.net" && e.new_forwards == 1)
        );

        // pinned_only filters to only nythe@mailx.net
        let pinned_prefs = AlertPreferences {
            pinned_only: true,
            ..prefs
        };
        let (pinned_out, _) = compute_alias_activity_delta(
            &[a1_next, a2_next, a3_inbound],
            Some(&baseline),
            &pinned_prefs,
            true,
        );
        assert_eq!(pinned_out.events.len(), 1);
        assert_eq!(pinned_out.events[0].alias_email, "nythe@mailx.net");
        assert!(pinned_out.hide_details);
    }

    #[test]
    fn trackers_report_decodes_mailx_url_and_raw_fragment_offline() {
        // {"n":3,"t":[{"d":"track.example.com","e":"img","r":"tiny"},{"d":"pixel.ads.net","e":"link","r":"domain"}]}
        let b64 = "eyJuIjozLCJ0IjpbeyJkIjoidHJhY2suZXhhbXBsZS5jb20iLCJlIjoiaW1nIiwiciI6InRpbnkifSx7ImQiOiJwaXhlbC5hZHMubmV0IiwiZSI6ImxpbmsiLCJyIjoiZG9tYWluIn1dfQ";
        let full_url = format!("https://mailx.net/trackers-report#{b64}");
        let r1 = decode_trackers_report(&full_url).expect("valid report URL");
        assert_eq!(r1.total, 3);
        assert_eq!(r1.trackers.len(), 2);
        assert_eq!(r1.trackers[0].domain, "track.example.com");
        assert_eq!(r1.trackers[0].element_label, "Image");
        assert_eq!(r1.trackers[0].reason_label, "Tiny image");
        assert_eq!(r1.trackers[1].element_label, "Prefetch link");
        assert_eq!(r1.trackers[1].reason_label, "Known tracker domain");

        let shared = format!("Check removed trackers: {full_url} (sent via Mailx)");
        let r2 = decode_trackers_report(&shared).expect("shared text URL");
        assert_eq!(r1, r2);

        let r3 = decode_trackers_report(b64).expect("raw fragment");
        assert_eq!(r1, r3);

        assert_eq!(
            decode_trackers_report("https://mailx.net/trackers-report#not-valid-json"),
            Err(ValidationError::InvalidTrackersReport)
        );
    }

    #[test]
    fn https_url_blocks_cleartext_http() {
        assert_eq!(
            validate_https_server_url("http://api.mailx.net"),
            Err(ValidationError::CleartextHttpBlocked)
        );
        assert_eq!(
            validate_https_server_url("https://mailx.example.org/"),
            Ok("https://mailx.example.org".into())
        );
        assert_eq!(
            validate_https_server_url(""),
            Ok(DEFAULT_MAILX_API_URL.into())
        );
    }

    #[test]
    fn pause_range_enforces_1_to_10_and_24h_is_1_day() {
        assert!(validate_pause_request(&AliasPauseReq::one_day()).is_ok());
        assert_eq!(AliasPauseReq::one_day().value, 1);
        assert_eq!(AliasPauseReq::one_day().unit, PauseUnit::Days);
        assert!(
            validate_pause_request(&AliasPauseReq {
                value: 0,
                unit: PauseUnit::Hours
            })
            .is_err()
        );
        assert!(
            validate_pause_request(&AliasPauseReq {
                value: 11,
                unit: PauseUnit::Hours
            })
            .is_err()
        );
    }

    #[test]
    fn pgp_armor_rejects_private_key_and_accepts_pqc_v6_public_key() {
        assert_eq!(
            validate_pgp_public_key_armor(
                "-----BEGIN PGP PRIVATE KEY BLOCK-----\nabc\n-----END PGP PRIVATE KEY BLOCK-----"
            ),
            Err(ValidationError::PrivatePgpKeyRejected)
        );
        assert!(
            validate_pgp_public_key_armor(
                "-----BEGIN PGP PUBLIC KEY BLOCK-----\nVersion: OpenPGP v6 ML-KEM\n\nmQINBF...\n-----END PGP PUBLIC KEY BLOCK-----"
            )
            .is_ok()
        );
    }

    #[test]
    fn csv_cell_escapes_formula_injection_and_bom() {
        assert_eq!(sanitize_csv_cell("\u{FEFF}=CMD()"), "'=CMD()");
        assert_eq!(sanitize_csv_cell("+1234"), "'+1234");
        assert_eq!(sanitize_csv_cell("normal note"), "normal note");
    }

    #[test]
    fn csv_export_sanitizes_formulas_and_preserves_quoted_commas() {
        let raw = "\u{FEFF}alias,description,enabled,recipients\r\nshop@mailx.net,\"=HYPERLINK(\"\"https://evil\"\"), note\",true,me@example.com\r\nbank@mailx.net,+SUM(A1:A2),false,a@x.com,b@x.com\n";
        let safe = sanitize_csv_export(raw);
        let lines: Vec<&str> = safe.lines().collect();
        assert_eq!(lines[0], "alias,description,enabled,recipients");
        assert_eq!(
            lines[1],
            "shop@mailx.net,\"'=HYPERLINK(\"\"https://evil\"\"), note\",true,me@example.com"
        );
        assert_eq!(
            lines[2],
            "bank@mailx.net,'+SUM(A1:A2),false,a@x.com,b@x.com"
        );
    }

    #[test]
    fn semver_comparison_handles_upgrades_and_prereleases() {
        assert!(is_newer_semver("0.4.0", "0.5.0"));
        assert!(is_newer_semver("v0.4.0", "v0.4.1"));
        assert!(is_newer_semver("0.5.0-rc1", "0.5.0"));
        assert!(!is_newer_semver("0.5.0", "0.5.0"));
        assert!(!is_newer_semver("0.5.0", "0.4.9"));
        assert!(!is_newer_semver("invalid", "0.5.0"));
    }

    #[test]
    fn announcement_html_and_https_link_filter() {
        assert_eq!(
            sanitize_announcement_html("<p>Hello <b>Mailx</b> &amp; Nythe</p>"),
            "Hello Mailx & Nythe"
        );
        assert!(validate_https_link("javascript:alert(1)").is_none());
        assert!(validate_https_link("http://evil.example").is_none());
        assert!(validate_https_link("https://mailx.net/blog").is_some());
    }

    #[test]
    fn rule_dry_run_detects_block_and_forward_conflict() {
        let draft = RuleDraft {
            name: "Spam".into(),
            operator: "AND".into(),
            conditions: vec![RuleCondition {
                cond_type: "sender".into(),
                match_mode: "contains".into(),
                values: vec!["promo".into()],
            }],
            actions: vec![
                RuleAction {
                    action_type: "block".into(),
                    value: String::new(),
                },
                RuleAction {
                    action_type: "forward_to".into(),
                    value: "rcp-uuid-1".into(),
                },
            ],
            forwards: true,
            replies: false,
            sends: false,
        };
        assert!(validate_rule_limits(&draft, 0).is_ok());
        assert!(!check_rule_conflicts(&draft).is_empty());
    }

    #[test]
    fn send_from_alias_matches_mailx_reverse_alias_format() {
        assert_eq!(
            build_send_from_alias_address("misty.pine42@mailx.net", "support@stripe.com"),
            Ok("misty.pine42+support=stripe.com@mailx.net".into())
        );
        assert_eq!(
            build_send_from_alias_address("*+shop123@mailx.net", "support@stripe.com"),
            Err(ValidationError::WildcardAliasCannotSend)
        );
        assert_eq!(
            build_send_from_alias_address("misty.pine42@mailx.net", "not-an-email"),
            Err(ValidationError::InvalidEmail)
        );
    }

    #[test]
    fn create_alias_draft_enforces_custom_and_wildcard_rules() {
        use crate::models::WildcardDelimiter;

        let base = CreateAliasDraft {
            domain: "mailx.net".into(),
            is_custom_domain: false,
            format: AliasFormat::Words,
            enabled: true,
            description: "Shopping".into(),
            recipients: "me@example.com".into(),
            from_name: "Alex".into(),
            local_part: String::new(),
            wildcard_local_part: String::new(),
            wildcard_delimiter: WildcardDelimiter::Plus,
        };
        assert!(validate_create_alias_draft(&base).is_ok());

        // Custom format on built-in domain rejected
        let mut custom_builtin = base.clone();
        custom_builtin.format = AliasFormat::Custom;
        custom_builtin.local_part = "shop".into();
        assert_eq!(
            validate_create_alias_draft(&custom_builtin),
            Err(ValidationError::CustomFormatRequiresCustomDomain)
        );

        // Custom format on custom domain accepted
        custom_builtin.is_custom_domain = true;
        custom_builtin.domain = "11111111-1111-1111-1111-111111111111".into();
        assert!(validate_create_alias_draft(&custom_builtin).is_ok());

        // Wildcard suffix length 6..=12 alphanum enforced
        let mut wc = base.clone();
        wc.format = AliasFormat::Wildcard;
        wc.wildcard_local_part = "short".into();
        assert_eq!(
            validate_create_alias_draft(&wc),
            Err(ValidationError::InvalidWildcardLocalPart)
        );
        wc.wildcard_local_part = "shop1234".into();
        assert!(validate_create_alias_draft(&wc).is_ok());
    }

    #[test]
    fn activation_otp_requires_exact_6_chars() {
        assert_eq!(validate_activation_otp(" 482910 "), Ok("482910".into()));
        assert_eq!(
            validate_activation_otp("12345"),
            Err(ValidationError::InvalidActivationOtp)
        );
        assert_eq!(
            validate_activation_otp("1234567"),
            Err(ValidationError::InvalidActivationOtp)
        );
    }

    #[test]
    fn fqdn_and_blocklist_normalization_matches_mailx() {
        assert_eq!(validate_fqdn("  Example.DEV. "), Ok("example.dev".into()));
        assert_eq!(
            validate_fqdn("@sub.example.org"),
            Ok("sub.example.org".into())
        );
        assert_eq!(
            validate_fqdn("localhost"),
            Err(ValidationError::InvalidDomainName)
        );
        assert_eq!(
            validate_fqdn("-bad.example.com"),
            Err(ValidationError::InvalidDomainName)
        );

        assert_eq!(
            normalize_and_validate_blocklist_entry(BlocklistType::Domain, "@Spam.Example.COM"),
            Ok("spam.example.com".into())
        );
        assert_eq!(
            normalize_and_validate_blocklist_entry(BlocklistType::Email, "  Abuse@Spam.Net "),
            Ok("abuse@spam.net".into())
        );
        assert_eq!(
            normalize_and_validate_blocklist_entry(BlocklistType::Email, "not-an-email"),
            Err(ValidationError::InvalidEmail)
        );
    }

    #[test]
    fn rule_dry_run_evaluator_matches_ordered_rules_and_stops_on_block() {
        let draft = RuleDraft {
            name: "Block newsletters".into(),
            operator: "AND".into(),
            conditions: vec![RuleCondition {
                cond_type: "is_mailing_list".into(),
                match_mode: String::new(),
                values: vec![],
            }],
            actions: vec![RuleAction {
                action_type: "block".into(),
                value: String::new(),
            }],
            forwards: true,
            replies: false,
            sends: false,
        };
        assert!(validate_rule_limits(&draft, 0).is_ok());

        let rules = vec![
            Rule {
                id: "r1".into(),
                name: "Block spam domain".into(),
                order: 0,
                operator: "AND".into(),
                conditions: vec![RuleCondition {
                    cond_type: "sender_domain".into(),
                    match_mode: "ends_with".into(),
                    values: vec!["spam.example".into()],
                }],
                actions: vec![RuleAction {
                    action_type: "block".into(),
                    value: String::new(),
                }],
                forwards: true,
                replies: false,
                sends: false,
                active: true,
                applied: 4,
                last_applied_at: None,
                invalid_recipients: false,
            },
            Rule {
                id: "r2".into(),
                name: "Should not run after block".into(),
                order: 1,
                operator: "AND".into(),
                conditions: vec![RuleCondition {
                    cond_type: "subject".into(),
                    match_mode: "contains".into(),
                    values: vec!["offer".into()],
                }],
                actions: vec![RuleAction {
                    action_type: "replace_subject".into(),
                    value: "[Promo] {subject}".into(),
                }],
                forwards: true,
                replies: false,
                sends: false,
                active: true,
                applied: 0,
                last_applied_at: None,
                invalid_recipients: false,
            },
        ];

        let input = RuleDryRunInput {
            sender: "deals@mail.spam.example".into(),
            sender_name: "Deals".into(),
            subject: "Special offer".into(),
            alias: "shop@mailx.net".into(),
            alias_description: "Shopping".into(),
            destination: String::new(),
            direction: "forward".into(),
            is_mailing_list: true,
            has_attachments: false,
            alias_is_wildcard: false,
        };
        let results = evaluate_rules_dry_run(&rules, &input);
        assert_eq!(results.len(), 1);
        assert!(results[0].matched);
        assert!(results[0].stopped_processing);
    }

    #[test]
    fn new_password_complexity_enforces_mailx_policy() {
        assert_eq!(
            validate_new_password("short1!A"),
            Err(ValidationError::InvalidPasswordLength)
        );
        assert_eq!(
            validate_new_password("alllowercase1234!"),
            Err(ValidationError::WeakPasswordComplexity)
        );
        assert_eq!(
            validate_new_password("NoSpecialChar1234"),
            Err(ValidationError::WeakPasswordComplexity)
        );
        assert!(validate_new_password("Str0ng!Passphrase").is_ok());
    }

    #[test]
    fn format_send_from_alias_handles_wildcard_and_from_name() {
        let res = format_send_from_alias(
            "*+shop123@mailx.net",
            true,
            "amazon!",
            "support@stripe.com",
            "Jane \"Ops\" Doe",
        )
        .expect("formatted wildcard");
        assert_eq!(res.address, "amazon+shop123+support=stripe.com@mailx.net");
        assert_eq!(res.local_part, "amazon+shop123");
        assert_eq!(res.encoded_target, "+support=stripe.com");
        assert_eq!(res.domain, "mailx.net");
        assert_eq!(
            res.formatted_with_name,
            "\"Jane \\\"Ops\\\" Doe\" <amazon+shop123+support=stripe.com@mailx.net>"
        );
    }

    #[test]
    fn smart_search_operators_filter_tags_domains_blocks_and_flags() {
        let now = Utc::now();
        let a1: Alias = serde_json::from_str(
            r#"{"id":"1","name":"bank@zero.mailx.net","description":"Vault","enabled":true,"pinned":true,"stats":{"forwards":10,"blocks":7}}"#,
        )
        .expect("a1");
        let a2: Alias = serde_json::from_str(
            r#"{"id":"2","name":"*+wc1234@mailx.net","wildcard":true,"enabled":true,"stats":{"forwards":1,"blocks":0}}"#,
        )
        .expect("a2");
        let mut labels = std::collections::BTreeMap::new();
        labels.insert(
            "1".into(),
            AliasLabel {
                color_index: 1,
                tags: vec!["Finance".into()],
            },
        );
        let all = vec![a1, a2];
        assert_eq!(
            filter_aliases_locally_with_labels(
                &all,
                &labels,
                "tag:fin domain:zero has:blocks is:pinned",
                AliasFilter::All,
                AliasSort::Newest,
                now
            )
            .len(),
            1
        );
        assert_eq!(
            filter_aliases_locally_with_labels(
                &all,
                &labels,
                "is:wildcard",
                AliasFilter::All,
                AliasSort::Newest,
                now
            )
            .len(),
            1
        );
    }

    #[test]
    fn parse_announcement_notice_extracts_date_blocks_and_filters_xss_links() {
        let parsed = parse_announcement_notice(
            "Tracker Protection Release - 2026-11-11",
            "<h3>Highlights</h3><p>Strips tracking pixels.</p><ul><li>Blocks beacons</li></ul><a href=\"javascript:alert(1)\">Bad</a><a href=\"https://mailx.net/changelog\">Read changelog</a>",
            "https://mailx.net/blog",
        );
        assert_eq!(parsed.title, "Tracker Protection Release");
        assert_eq!(parsed.date_label, "Nov 11, 2026");
        assert_eq!(parsed.category, "Privacy & Security");
        assert!(
            parsed
                .blocks
                .iter()
                .any(|b| b.kind == NoticeBlockKind::Heading)
        );
        assert!(
            parsed
                .blocks
                .iter()
                .any(|b| b.kind == NoticeBlockKind::Bullet)
        );
        assert!(
            parsed
                .blocks
                .iter()
                .any(|b| b.kind == NoticeBlockKind::Link && b.url == "https://mailx.net/changelog")
        );
        assert!(!parsed.blocks.iter().any(|b| b.url.contains("javascript:")));
    }

    #[test]
    fn summarize_subscription_triggers_14d_and_3d_warnings() {
        let now = Utc::now();
        let sub_10d = Subscription {
            id: "s1".into(),
            sub_type: "ivpn".into(),
            active_until: Some(now + chrono::Duration::days(10) + chrono::Duration::hours(2)),
            tier: "Tier 3".into(),
            status: "active".into(),
            outage: false,
            terminated: false,
            terminated_at: None,
        };
        let sum = summarize_subscription(&sub_10d, now);
        assert_eq!(sum.urgency, SubscriptionUrgency::Warning30d);
        assert!(sum.should_warn_14d);
        assert!(!sum.should_warn_3d);

        let mut sub_2d = sub_10d;
        sub_2d.active_until = Some(now + chrono::Duration::days(2) + chrono::Duration::hours(2));
        let sum2 = summarize_subscription(&sub_2d, now);
        assert_eq!(sum2.urgency, SubscriptionUrgency::Critical7d);
        assert!(sum2.should_warn_3d);
        assert!(!sum2.should_warn_14d);
    }

    #[test]
    fn smtp_bounce_diagnoser_and_offline_hygiene_audit_detect_issues() {
        let d1 = diagnose_smtp_bounce("bounce", "452 4.2.2", "Mailbox full");
        assert_eq!(d1.code, "452 4.2.2");
        assert!(d1.title.contains("full"));

        let now = Utc::now();
        let spammy: Alias = serde_json::from_str(
            r#"{"id":"a1","name":"leaked@mailx.net","enabled":true,"stats":{"forwards":2,"blocks":19}}"#,
        )
        .expect("spammy");
        let dormant = Alias {
            id: "a2".into(),
            created_at: Some(now - chrono::Duration::days(30)),
            deleted_at: None,
            name: "old@mailx.net".into(),
            enabled: true,
            description: String::new(),
            recipients: "me@example.com".into(),
            from_name: String::new(),
            wildcard: false,
            origin: crate::models::AliasOrigin::Manual,
            pinned: false,
            paused_until: None,
            stats: crate::models::AliasStats::default(),
            is_custom_domain: false,
            is_domain_verified: None,
            is_domain_enabled: true,
        };
        let rcp = Recipient {
            id: "r1".into(),
            created_at: None,
            email: "me@example.com".into(),
            is_active: true,
            pgp_key: String::new(),
            pgp_enabled: false,
            pgp_inline: false,
        };
        let report = run_offline_hygiene_audit(&[spammy, dormant], &[], &[rcp], now);
        assert_eq!(report.spam_magnets.len(), 1);
        assert_eq!(report.dormant_aliases.len(), 1);
        assert_eq!(report.recipients_without_pgp.len(), 1);
        assert_eq!(report.total_issues, 3);
    }

    proptest! {
        #[test]
        fn server_search_sanitizer_only_emits_allowed_ascii(s in ".*") {
            let clean = sanitize_alias_search_for_server(&s);
            for ch in clean.chars() {
                prop_assert!(ch.is_ascii_alphanumeric() || matches!(ch, '-' | ' ' | '.' | '_' | '+' | '@'));
            }
        }
    }
}
