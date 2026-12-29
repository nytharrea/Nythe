use chrono::{DateTime, Utc};
use serde::{Deserialize, Deserializer, Serialize, Serializer};

/// Official `ivpn/mailx` alias limits & server constants (`593d037` / v1.15.6).
pub const MAX_ALIAS_PAGE_LIMIT: u32 = 1000;
pub const MAX_BULK_ALIAS_IDS: usize = 500;
pub const MIN_PAUSE_VALUE: u32 = 1;
pub const MAX_PAUSE_VALUE: u32 = 10;
pub const MIN_WILDCARD_LOCAL_LEN: usize = 6;
pub const MAX_WILDCARD_LOCAL_LEN: usize = 12;
pub const MAX_WILDCARDS_PER_DOMAIN: usize = 2;
pub const MAX_FROM_NAME_CHARS: usize = 64;
pub const MAX_BLOCKLIST_ITEMS: usize = 1000;
pub const MAX_BLOCKLIST_PAGE_LIMIT: u32 = 100;
pub const ACCESS_KEY_EXACT_LEN: usize = 85;
pub const ACTIVATION_OTP_LEN: usize = 6;
pub const DELETE_USER_OTP_LEN: usize = 8;
pub const RESET_PASSWORD_TOKEN_LEN: usize = 32;
pub const TOTP_MIN_LEN: usize = 6;
pub const TOTP_MAX_LEN: usize = 10;

/// Exact 9 server limits from `ivpn/mailx` `model/rule.go`.
pub const MAX_RULES: usize = 50;
pub const MAX_RULE_CONDITIONS: usize = 5;
pub const MAX_RULE_ACTIONS: usize = 5;
pub const MAX_RULE_CONDITION_VALUES: usize = 20;
pub const MAX_RULE_CONDITION_VALUE_LEN: usize = 255;
pub const MAX_RULE_NAME_LEN: usize = 50;
pub const MAX_RULE_ACTION_VALUE_LEN: usize = 100;
pub const MAX_RULE_SUBJECT_LEN: usize = 998;

pub fn deserialize_null_default<'de, D, T>(deserializer: D) -> Result<T, D::Error>
where
    T: Default + Deserialize<'de>,
    D: Deserializer<'de>,
{
    let opt = Option::deserialize(deserializer)?;
    Ok(opt.unwrap_or_default())
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum AliasOrigin {
    #[default]
    Manual = 0,
    Inbound = 1,
    Import = 2,
}

impl Serialize for AliasOrigin {
    fn serialize<S: Serializer>(&self, s: S) -> Result<S::Ok, S::Error> {
        s.serialize_i32(*self as i32)
    }
}

impl<'de> Deserialize<'de> for AliasOrigin {
    fn deserialize<D: Deserializer<'de>>(d: D) -> Result<Self, D::Error> {
        match i32::deserialize(d)? {
            0 => Ok(Self::Manual),
            1 => Ok(Self::Inbound),
            2 => Ok(Self::Import),
            other => Err(serde::de::Error::custom(format!(
                "invalid AliasOrigin: {other}"
            ))),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasStats {
    #[serde(default)]
    pub forwards: i64,
    #[serde(default)]
    pub blocks: i64,
    #[serde(default)]
    pub replies: i64,
    #[serde(default)]
    pub sends: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Alias {
    pub id: String,
    #[serde(default)]
    pub created_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub deleted_at: Option<DateTime<Utc>>,
    pub name: String,
    #[serde(default)]
    pub enabled: bool,
    #[serde(default)]
    pub description: String,
    /// Comma-separated recipient emails (Mailx wire format).
    #[serde(default)]
    pub recipients: String,
    #[serde(default)]
    pub from_name: String,
    #[serde(default)]
    pub wildcard: bool,
    #[serde(default)]
    pub origin: AliasOrigin,
    #[serde(default)]
    pub pinned: bool,
    #[serde(default)]
    pub paused_until: Option<DateTime<Utc>>,
    #[serde(default)]
    pub stats: AliasStats,
    #[serde(default)]
    pub is_custom_domain: bool,
    #[serde(default)]
    pub is_domain_verified: Option<bool>,
    #[serde(default = "default_true")]
    pub is_domain_enabled: bool,
}

fn default_true() -> bool {
    true
}

impl Alias {
    pub fn is_paused_at(&self, now: DateTime<Utc>) -> bool {
        self.paused_until.is_some_and(|until| until > now)
    }

    pub fn is_deleted(&self) -> bool {
        self.deleted_at.is_some()
    }

    /// Mailx forbids `DELETE /v1/alias/forget/:id` on built-in domains so addresses stay reserved.
    pub fn can_forget_permanently(&self) -> bool {
        self.is_deleted() && self.is_custom_domain
    }

    /// Mailx flags custom-domain aliases whose domain is unverified or disabled.
    pub fn is_domain_issue(&self) -> bool {
        self.is_custom_domain && (self.is_domain_verified == Some(false) || !self.is_domain_enabled)
    }

    pub fn local_and_domain(&self) -> (&str, &str) {
        self.name
            .split_once('@')
            .unwrap_or((self.name.as_str(), ""))
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasList {
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub aliases: Vec<Alias>,
    #[serde(default)]
    pub total: u64,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum PauseUnit {
    Hours,
    Days,
    Weeks,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasPauseReq {
    pub value: u32,
    pub unit: PauseUnit,
}

impl AliasPauseReq {
    /// Mailx enforces `value` in `1..=10`; 24 hours MUST be sent as `{ value: 1, unit: "days" }`.
    pub fn one_day() -> Self {
        Self {
            value: 1,
            unit: PauseUnit::Days,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasPauseRes {
    #[serde(default)]
    pub message: String,
    #[serde(default)]
    pub paused_until: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct User {
    pub id: String,
    #[serde(default)]
    pub created_at: Option<DateTime<Utc>>,
    pub email: String,
    #[serde(default)]
    pub is_active: bool,
    #[serde(default)]
    pub totp_enabled: bool,
    #[serde(default)]
    pub has_password: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Subscription {
    pub id: String,
    #[serde(default, rename = "type")]
    pub sub_type: String,
    #[serde(default, alias = "activeUntil")]
    pub active_until: Option<DateTime<Utc>>,
    #[serde(default)]
    pub tier: String,
    #[serde(default)]
    pub status: String,
    #[serde(default)]
    pub outage: bool,
    #[serde(default)]
    pub terminated: bool,
    #[serde(default)]
    pub terminated_at: Option<DateTime<Utc>>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct CustomDomainSummary {
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub enabled: bool,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct DefaultsResponse {
    #[serde(default)]
    pub id: String,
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
    #[serde(default)]
    pub from_name: String,
    #[serde(default)]
    pub log_issues: bool,
    #[serde(default)]
    pub remove_header: bool,
    #[serde(default)]
    pub list_unsubscribe_behaviour: i32,
    #[serde(default)]
    pub block_trackers: bool,
}

/// Strictly locked 0..=4 ordinals matching `ivpn/mailx` `model/settings.go`.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(i32)]
pub enum ListUnsubscribeBehaviour {
    OriginalWithFallback = 0,
    Deactivate = 1,
    Delete = 2,
    BlockEmail = 3,
    BlockDomain = 4,
}

impl TryFrom<i32> for ListUnsubscribeBehaviour {
    type Error = &'static str;

    fn try_from(value: i32) -> Result<Self, Self::Error> {
        match value {
            0 => Ok(Self::OriginalWithFallback),
            1 => Ok(Self::Deactivate),
            2 => Ok(Self::Delete),
            3 => Ok(Self::BlockEmail),
            4 => Ok(Self::BlockDomain),
            _ => Err("list_unsubscribe_behaviour must be in 0..=4"),
        }
    }
}

/// 3-axis domain health state machine derived from `owner_verified_at`,
/// `mx_verified_at`, `send_verified_at`, and `enabled`.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum DomainHealth {
    OwnerMissing,
    MxMissing,
    SendMissing,
    FullyVerified,
    Disabled,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct CustomDomain {
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub description: String,
    #[serde(default)]
    pub recipient: String,
    #[serde(default)]
    pub from_name: String,
    #[serde(default)]
    pub enabled: bool,
    #[serde(default)]
    pub catch_all: bool,
    #[serde(default)]
    pub create_alias: bool,
    #[serde(default)]
    pub owner_verified_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub mx_verified_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub send_verified_at: Option<DateTime<Utc>>,
}

impl CustomDomain {
    pub fn health(&self) -> DomainHealth {
        if !self.enabled {
            return DomainHealth::Disabled;
        }
        if self.owner_verified_at.is_none() {
            return DomainHealth::OwnerMissing;
        }
        if self.mx_verified_at.is_none() {
            return DomainHealth::MxMissing;
        }
        if self.send_verified_at.is_none() {
            return DomainHealth::SendMissing;
        }
        DomainHealth::FullyVerified
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct DnsConfig {
    #[serde(default)]
    pub verify: String,
    #[serde(default)]
    pub domain: String,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub dkim_selectors: Vec<String>,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub mx_hosts: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DnsRecordCheck {
    pub name: String,
    #[serde(default)]
    pub passed: bool,
    #[serde(default)]
    pub error: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DnsVerifyOutcome {
    pub all_passed: bool,
    pub message: String,
    pub checks: Vec<DnsRecordCheck>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum BlocklistType {
    Email,
    Domain,
}

impl BlocklistType {
    pub const fn as_wire(self) -> &'static str {
        match self {
            Self::Email => "email",
            Self::Domain => "domain",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct BlocklistItem {
    pub id: String,
    #[serde(default)]
    pub created_at: Option<DateTime<Utc>>,
    #[serde(rename = "type")]
    pub item_type: BlocklistType,
    pub value: String,
    #[serde(default)]
    pub blocked: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct BlocklistList {
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub items: Vec<BlocklistItem>,
    #[serde(default)]
    pub total: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DeliveryLog {
    pub id: String,
    #[serde(default)]
    pub created_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub attempted_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub log_type: String,
    #[serde(default)]
    pub from: String,
    #[serde(default)]
    pub destination: String,
    #[serde(default)]
    pub message: String,
    #[serde(default)]
    pub status: String,
    #[serde(default)]
    pub remote_mta: String,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct AccountSettings {
    #[serde(default)]
    pub id: String,
    #[serde(default)]
    pub domain: String,
    #[serde(default)]
    pub recipient: String,
    #[serde(default)]
    pub from_name: String,
    #[serde(default)]
    pub alias_format: String,
    #[serde(default)]
    pub log_issues: bool,
    #[serde(default)]
    pub remove_header: bool,
    #[serde(default)]
    pub list_unsubscribe_behaviour: i32,
    #[serde(default = "default_true")]
    pub block_trackers: bool,
}

/// All 5 `MessageType` values returned by `GET /v1/user/stats` (`model/message.go`).
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(i32)]
pub enum MessageType {
    Forward = 0,
    Block = 1,
    Reply = 2,
    Send = 3,
    FailBounce = 4,
}

impl TryFrom<i32> for MessageType {
    type Error = &'static str;

    fn try_from(value: i32) -> Result<Self, Self::Error> {
        match value {
            0 => Ok(Self::Forward),
            1 => Ok(Self::Block),
            2 => Ok(Self::Reply),
            3 => Ok(Self::Send),
            4 => Ok(Self::FailBounce),
            _ => Err("unknown MessageType"),
        }
    }
}

/// All 11 delivery `LogType` variants (`model/log.go`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum LogType {
    Bounce,
    DeferredDelivery,
    FailedDelivery,
    BlockedSender,
    BlockedByRule,
    InactiveSubscription,
    DisabledAlias,
    DisabledDomain,
    PausedAlias,
    NoRecipients,
    UnauthorisedSend,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RuleCondition {
    #[serde(rename = "type")]
    pub cond_type: String,
    #[serde(rename = "match", default)]
    pub match_mode: String,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub values: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RuleAction {
    #[serde(rename = "type")]
    pub action_type: String,
    #[serde(default)]
    pub value: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RuleDraft {
    pub name: String,
    pub operator: String,
    pub conditions: Vec<RuleCondition>,
    pub actions: Vec<RuleAction>,
    pub forwards: bool,
    pub replies: bool,
    pub sends: bool,
}

/// Persisted server rule (`GET /v1/rules`, `POST /v1/rule`, `PUT /v1/rule/:id`).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Rule {
    pub id: String,
    #[serde(default)]
    pub name: String,
    #[serde(default)]
    pub order: i32,
    #[serde(default)]
    pub operator: String,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub conditions: Vec<RuleCondition>,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub actions: Vec<RuleAction>,
    #[serde(default)]
    pub forwards: bool,
    #[serde(default)]
    pub replies: bool,
    #[serde(default)]
    pub sends: bool,
    #[serde(default = "default_true")]
    pub active: bool,
    #[serde(default)]
    pub applied: i64,
    #[serde(default)]
    pub last_applied_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub invalid_recipients: bool,
}

/// API Access Key metadata (`GET /v1/accesskeys`).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AccessKey {
    pub id: String,
    #[serde(default)]
    pub name: String,
    #[serde(default)]
    pub created_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub expires_at: Option<DateTime<Utc>>,
}

/// TOTP enrollment payload (`PUT /v1/user/totp/enable`).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TotpSetup {
    #[serde(default)]
    pub secret: String,
    #[serde(default)]
    pub account: String,
    #[serde(default)]
    pub uri: String,
}

/// TOTP backup code payload (`PUT /v1/user/totp/enable/confirm`).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TotpBackup {
    #[serde(default)]
    pub backup: String,
}

/// Sample message input for offline rule dry-run simulation.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RuleDryRunInput {
    pub sender: String,
    pub sender_name: String,
    pub subject: String,
    pub alias: String,
    pub alias_description: String,
    pub destination: String,
    pub direction: String, // "forward" | "reply" | "send"
    pub is_mailing_list: bool,
    pub has_attachments: bool,
    pub alias_is_wildcard: bool,
}

/// Per-rule evaluation outcome from offline dry-run simulation.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RuleDryRunMatch {
    pub rule_id: String,
    pub rule_name: String,
    pub matched: bool,
    pub stopped_processing: bool,
    pub actions_summary: Vec<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AliasFilter {
    All,
    Active,
    Paused,
    Pinned,
    Trash,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AliasSort {
    Newest,
    Oldest,
    NameAsc,
    NameDesc,
    MostActive,
}

/// Official `ivpn/mailx` alias creation formats (`model/alias_name.go`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum AliasFormat {
    #[default]
    Words,
    Random,
    Uuid,
    Custom,
    Wildcard,
}

impl AliasFormat {
    pub const fn as_wire(self) -> &'static str {
        match self {
            Self::Words => "words",
            Self::Random => "random",
            Self::Uuid => "uuid",
            Self::Custom => "custom",
            Self::Wildcard => "wildcard",
        }
    }

    pub fn from_wire(raw: &str) -> Self {
        match raw.trim().to_ascii_lowercase().as_str() {
            "random" | "random_chars" => Self::Random,
            "uuid" => Self::Uuid,
            "custom" => Self::Custom,
            "wildcard" => Self::Wildcard,
            _ => Self::Words,
        }
    }
}

/// Wildcard alias suffix delimiters supported by `ivpn/mailx` (`model/alias_name.go`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum WildcardDelimiter {
    #[default]
    #[serde(rename = "+")]
    Plus,
    #[serde(rename = ".")]
    Dot,
}

impl WildcardDelimiter {
    pub const fn as_wire(self) -> &'static str {
        match self {
            Self::Plus => "+",
            Self::Dot => ".",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CreateAliasDraft {
    /// Built-in domain FQDN or custom domain UUID.
    pub domain: String,
    pub is_custom_domain: bool,
    pub format: AliasFormat,
    pub enabled: bool,
    pub description: String,
    /// Comma-separated verified recipient email addresses.
    pub recipients: String,
    pub from_name: String,
    pub local_part: String,
    pub wildcard_local_part: String,
    pub wildcard_delimiter: WildcardDelimiter,
}

#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
pub struct CreateAliasResponse {
    #[serde(default)]
    pub message: String,
    pub alias: Alias,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Recipient {
    pub id: String,
    #[serde(default)]
    pub created_at: Option<DateTime<Utc>>,
    pub email: String,
    #[serde(default)]
    pub is_active: bool,
    /// Mailx returns a 64-char hash if a key is stored, or empty string if absent.
    #[serde(default)]
    pub pgp_key: String,
    #[serde(default)]
    pub pgp_enabled: bool,
    #[serde(default)]
    pub pgp_inline: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct StatMessage {
    pub created_at: DateTime<Utc>,
    #[serde(rename = "type")]
    pub msg_type: i32,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct UserStats {
    #[serde(default)]
    pub forwards: i64,
    #[serde(default)]
    pub blocks: i64,
    #[serde(default)]
    pub replies: i64,
    #[serde(default)]
    pub sends: i64,
    #[serde(default)]
    pub aliases: i64,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub messages: Vec<StatMessage>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum ThemeMode {
    #[default]
    Amoled,
    Dark,
    Light,
    System,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum ThemePalette {
    #[default]
    #[serde(alias = "NytheAmoled", alias = "TitaniumSand", alias = "NytheBlueRed")]
    Obsidian,
    #[serde(alias = "BoxviCobalt", alias = "M3Lavender")]
    Sapphire,
    #[serde(alias = "TurkishTurquoise")]
    IznikTile,
    PureMono,
    #[serde(alias = "BotanicalSage")]
    Botanical,
    MaterialYou,
}

/// All 6 approved Nythe Atelier alias card shapes (Bevel surfaces removed).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum AliasCardStyle {
    #[default]
    AirlockKeycard,
    #[serde(alias = "SideCopyRail")]
    SideRailPro,
    SplitCapsule,
    ActionDock,
    Terminal,
    CompactRibbon,
}

/// All 3 approved snackbar / toast notification styles (`1A` default, `1B`, `1C`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum SnackbarStyle {
    #[default]
    FloatingPill,
    TopBanner,
    SplitCard,
}

/// All 3 approved New Alias modal sheet styles (`2A` default, `2B`, `2C`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum CreateAliasStyle {
    #[default]
    AirlockPreview,
    Express3Mode,
    ComposerDeck,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum AppIconChoice {
    #[default]
    ClassicBlueRed,
    Turquoise,
    Monochrome,
    LightMinimal,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Announcement {
    #[serde(default)]
    pub title: String,
    #[serde(default)]
    pub body: String,
    #[serde(default)]
    pub link: String,
}

/// Structured, XSS-free block parsed from Mailx service announcement HTML.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum NoticeBlockKind {
    Heading,
    Paragraph,
    Bullet,
    Link,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct NoticeBlock {
    pub kind: NoticeBlockKind,
    pub text: String,
    pub url: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ParsedNotice {
    pub id: String,
    pub title: String,
    pub date_label: String,
    pub category: String,
    pub excerpt: String,
    pub blocks: Vec<NoticeBlock>,
    pub link: String,
}

/// Subscription urgency classification calculated locally in Rust (`chrono`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
pub enum SubscriptionUrgency {
    #[default]
    Normal,
    Warning30d,
    Critical7d,
    Expired,
    Terminated,
    Outage,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct SubscriptionSummary {
    pub plan_label: String,
    pub status_label: String,
    pub formatted_expiry: String,
    pub days_remaining: i64,
    pub urgency: SubscriptionUrgency,
    pub should_warn_14d: bool,
    pub should_warn_3d: bool,
}

/// Plain-English local diagnosis of an SMTP delivery log error.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SmtpBounceDiagnosis {
    pub code: String,
    pub title: String,
    pub plain_summary: String,
    pub suggested_action: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum HygieneIssueKind {
    SpamMagnet,
    Dormant,
    DomainIssue,
    RecipientNoPgp,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct HygieneIssue {
    pub kind: HygieneIssueKind,
    pub target_id: String,
    pub title: String,
    pub detail: String,
    pub count: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct HygieneAuditReport {
    pub total_issues: u32,
    pub spam_magnets: Vec<HygieneIssue>,
    pub dormant_aliases: Vec<HygieneIssue>,
    pub domain_issues: Vec<HygieneIssue>,
    pub recipients_without_pgp: Vec<HygieneIssue>,
}

/// Structured reverse-alias result built and validated in Rust (`Send From Alias`).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct FormattedReverseAlias {
    pub address: String,
    pub local_part: String,
    pub encoded_target: String,
    pub domain: String,
    pub formatted_with_name: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasImportSkip {
    #[serde(default)]
    pub row: u32,
    #[serde(default)]
    pub alias: String,
    #[serde(default)]
    pub reason: String,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasImportResult {
    #[serde(default)]
    pub message: String,
    #[serde(default)]
    pub count: u32,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub skipped: Vec<AliasImportSkip>,
}

/// Self-hosted GitHub Release update manifest (`update.json` or GitHub Releases API fallback).
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct UpdateManifest {
    #[serde(default)]
    pub latest_version: String,
    #[serde(default)]
    pub tag: String,
    #[serde(default)]
    pub release_url: String,
    #[serde(default)]
    pub published_at: String,
    #[serde(default)]
    pub arm64_apk_url: String,
    #[serde(default)]
    pub arm64_sha256: String,
    #[serde(default)]
    pub universal_apk_url: String,
    #[serde(default)]
    pub universal_sha256: String,
    #[serde(default)]
    pub changelog: String,
}

/// Registered WebAuthn / Passkey credential (`GET /v1/user/credentials`).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct PasskeyCredential {
    pub id: String,
    #[serde(default)]
    pub created_at: Option<DateTime<Utc>>,
    #[serde(default)]
    pub user_id: String,
}

/// Server-reported wildcard quota and used delimiters for a domain (`GET /v1/alias/wildcard-domain-info`).
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct WildcardDomainInfo {
    #[serde(default)]
    pub count: u32,
    #[serde(default)]
    pub limit: u32,
    #[serde(default, deserialize_with = "deserialize_null_default")]
    pub delimiters_used: Vec<String>,
}

/// Encrypted on-device reverse-alias contact (zero-knowledge; stored only inside local vault).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasContact {
    pub id: String,
    pub alias_id: String,
    pub target_email: String,
    #[serde(default)]
    pub display_name: String,
    #[serde(default)]
    pub last_used_iso: String,
}

fn default_auto_clear_seconds() -> u32 {
    30
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct UiPreferences {
    #[serde(default)]
    pub theme_mode: ThemeMode,
    #[serde(default)]
    pub theme_palette: ThemePalette,
    #[serde(default)]
    pub app_icon: AppIconChoice,
    #[serde(default)]
    pub app_lock_enabled: bool,
    #[serde(default)]
    pub screenshot_protection: bool,
    #[serde(default)]
    pub reduced_motion: bool,
    #[serde(default, alias = "alias_card_layout")]
    pub alias_card_style: AliasCardStyle,
    #[serde(default = "default_true")]
    pub show_recessed_copy_bar: bool,
    #[serde(default = "default_true")]
    pub show_card_telemetry_bar: bool,
    #[serde(default)]
    pub snackbar_style: SnackbarStyle,
    #[serde(default)]
    pub create_alias_style: CreateAliasStyle,
    #[serde(default)]
    pub privacy_mask_enabled: bool,
    #[serde(default)]
    pub auto_clear_clipboard_enabled: bool,
    #[serde(default = "default_auto_clear_seconds")]
    pub auto_clear_clipboard_seconds: u32,
}

impl Default for UiPreferences {
    fn default() -> Self {
        Self {
            theme_mode: ThemeMode::Amoled,
            theme_palette: ThemePalette::Obsidian,
            app_icon: AppIconChoice::ClassicBlueRed,
            app_lock_enabled: false,
            screenshot_protection: false,
            reduced_motion: false,
            alias_card_style: AliasCardStyle::AirlockKeycard,
            show_recessed_copy_bar: true,
            show_card_telemetry_bar: true,
            snackbar_style: SnackbarStyle::FloatingPill,
            create_alias_style: CreateAliasStyle::AirlockPreview,
            privacy_mask_enabled: false,
            auto_clear_clipboard_enabled: false,
            auto_clear_clipboard_seconds: 30,
        }
    }
}

impl UiPreferences {
    pub fn sanitized(mut self) -> Self {
        self.auto_clear_clipboard_seconds = match self.auto_clear_clipboard_seconds {
            60 => 60,
            _ => 30,
        };
        self
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RemovedTracker {
    pub domain: String,
    pub element: String,
    pub element_label: String,
    pub reason: String,
    pub reason_label: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TrackersReport {
    pub total: u32,
    pub trackers: Vec<RemovedTracker>,
}

/// Opt-in background alias activity & plan alert preferences (default: background polling disabled).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct AlertPreferences {
    pub enabled: bool,
    pub interval_minutes: u32,
    pub pinned_only: bool,
    pub notify_forwards: bool,
    pub notify_blocks: bool,
    pub notify_bounces: bool,
    pub notify_service_notices: bool,
    pub spam_burst_only: bool,
    pub hide_alias_in_notification: bool,
    pub subscription_expiry_reminder: bool,
}

impl Default for AlertPreferences {
    fn default() -> Self {
        Self {
            enabled: false,
            interval_minutes: 15,
            pinned_only: false,
            notify_forwards: true,
            notify_blocks: true,
            notify_bounces: true,
            notify_service_notices: true,
            spam_burst_only: false,
            hide_alias_in_notification: false,
            subscription_expiry_reminder: true,
        }
    }
}

impl AlertPreferences {
    pub fn sanitized(mut self) -> Self {
        self.interval_minutes = match self.interval_minutes {
            15 | 30 | 60 | 180 => self.interval_minutes,
            m if m < 22 => 15,
            m if m < 45 => 30,
            m if m < 120 => 60,
            _ => 180,
        };
        if !self.notify_forwards
            && !self.notify_blocks
            && !self.notify_bounces
            && !self.notify_service_notices
        {
            self.notify_forwards = true;
        }
        self
    }
}

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasActivityBaselineEntry {
    pub forwards: i64,
    pub blocks: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasActivityEvent {
    pub alias_id: String,
    pub alias_email: String,
    pub alias_note: String,
    pub new_forwards: i64,
    pub new_blocks: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ActivityPollOutcome {
    pub baseline_initialized: bool,
    pub events: Vec<AliasActivityEvent>,
    pub checked_aliases: u32,
    pub hide_details: bool,
}

pub const MAX_LOCAL_LABEL_COLOR: u8 = 8;
pub const MAX_LOCAL_LABEL_TAGS: usize = 3;
pub const MAX_LOCAL_TAG_LEN: usize = 20;

/// On-device colored dot + compact tag chips attached to an alias ID (encrypted locally).
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct AliasLabel {
    #[serde(default)]
    pub color_index: u8,
    #[serde(default)]
    pub tags: Vec<String>,
}

impl AliasLabel {
    pub fn is_empty(&self) -> bool {
        self.color_index == 0 && self.tags.is_empty()
    }
}

#[cfg(test)]
#[allow(clippy::expect_used)]
mod tests {
    use super::*;

    #[test]
    fn list_unsubscribe_behaviour_ordinals_are_locked() {
        assert_eq!(
            ListUnsubscribeBehaviour::try_from(0),
            Ok(ListUnsubscribeBehaviour::OriginalWithFallback)
        );
        assert_eq!(
            ListUnsubscribeBehaviour::try_from(1),
            Ok(ListUnsubscribeBehaviour::Deactivate)
        );
        assert_eq!(
            ListUnsubscribeBehaviour::try_from(2),
            Ok(ListUnsubscribeBehaviour::Delete)
        );
        assert_eq!(
            ListUnsubscribeBehaviour::try_from(3),
            Ok(ListUnsubscribeBehaviour::BlockEmail)
        );
        assert_eq!(
            ListUnsubscribeBehaviour::try_from(4),
            Ok(ListUnsubscribeBehaviour::BlockDomain)
        );
        assert!(ListUnsubscribeBehaviour::try_from(5).is_err());
        assert!(ListUnsubscribeBehaviour::try_from(-1).is_err());
    }

    #[test]
    fn message_type_has_all_5_variants() {
        for v in 0..=4 {
            assert!(MessageType::try_from(v).is_ok());
        }
        assert!(MessageType::try_from(5).is_err());
    }

    #[test]
    fn domain_health_3_axis_machine() {
        let now = Utc::now();
        let mut d = CustomDomain {
            id: "d1".into(),
            name: "example.dev".into(),
            description: String::new(),
            recipient: String::new(),
            from_name: String::new(),
            enabled: true,
            catch_all: false,
            create_alias: false,
            owner_verified_at: None,
            mx_verified_at: None,
            send_verified_at: None,
        };
        assert_eq!(d.health(), DomainHealth::OwnerMissing);
        d.owner_verified_at = Some(now);
        assert_eq!(d.health(), DomainHealth::MxMissing);
        d.mx_verified_at = Some(now);
        assert_eq!(d.health(), DomainHealth::SendMissing);
        d.send_verified_at = Some(now);
        assert_eq!(d.health(), DomainHealth::FullyVerified);
        d.enabled = false;
        assert_eq!(d.health(), DomainHealth::Disabled);
    }

    #[test]
    fn forget_permanently_only_allowed_for_deleted_custom_domain() {
        let mut a: Alias = serde_json::from_str(
            r#"{"id":"1","name":"a@mailx.net","deleted_at":"2026-12-01T00:00:00Z","is_custom_domain":false}"#,
        )
        .expect("valid json");
        assert!(!a.can_forget_permanently());
        a.is_custom_domain = true;
        assert!(a.can_forget_permanently());
        a.deleted_at = None;
        assert!(!a.can_forget_permanently());
    }

    #[test]
    fn ui_preferences_deserializes_legacy_vault_payload_cleanly() {
        let legacy_json = r#"{
            "theme_mode":"Dark",
            "theme_palette":"TurkishTurquoise",
            "app_icon":"ClassicBlueRed",
            "compact_cards":true,
            "sculpted_cards":true,
            "card_surface":"PitchOledBevel",
            "alias_card_layout":"SideCopyRail"
        }"#;
        let prefs: UiPreferences = serde_json::from_str(legacy_json).expect("legacy prefs");
        assert_eq!(prefs.theme_mode, ThemeMode::Dark);
        assert_eq!(prefs.theme_palette, ThemePalette::IznikTile);
        assert_eq!(prefs.alias_card_style, AliasCardStyle::SideRailPro);
        assert!(prefs.show_recessed_copy_bar);
        assert!(prefs.show_card_telemetry_bar);
        assert_eq!(prefs.snackbar_style, SnackbarStyle::FloatingPill);
        assert_eq!(prefs.create_alias_style, CreateAliasStyle::AirlockPreview);
        assert!(!prefs.privacy_mask_enabled);
        assert!(!prefs.auto_clear_clipboard_enabled);
        assert_eq!(prefs.auto_clear_clipboard_seconds, 30);
    }

    #[test]
    fn null_slices_in_mailx_json_deserialize_as_empty_vecs() {
        let al: AliasList =
            serde_json::from_str(r#"{"aliases":null,"total":0}"#).expect("null aliases");
        assert!(al.aliases.is_empty());

        let wd: WildcardDomainInfo =
            serde_json::from_str(r#"{"count":0,"limit":2,"delimiters_used":null}"#)
                .expect("null delimiters");
        assert!(wd.delimiters_used.is_empty());

        let defs: DefaultsResponse =
            serde_json::from_str(r#"{"domains":null,"custom_domains":null,"recipients":null}"#)
                .expect("null defaults");
        assert!(defs.domains.is_empty());
        assert!(defs.custom_domains.is_empty());
        assert!(defs.recipients.is_empty());

        let stats: UserStats =
            serde_json::from_str(r#"{"forwards":3,"messages":null}"#).expect("null stats");
        assert!(stats.messages.is_empty());

        let imp: AliasImportResult =
            serde_json::from_str(r#"{"count":2,"skipped":null}"#).expect("null skipped");
        assert!(imp.skipped.is_empty());

        let rule: Rule = serde_json::from_str(r#"{"id":"r1","conditions":null,"actions":null}"#)
            .expect("null rule arrays");
        assert!(rule.conditions.is_empty());
        assert!(rule.actions.is_empty());
    }
}
