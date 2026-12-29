// Auto-generated UniFFI 0.33.0 kotlin-jni scaffolding targets Edition 2021 & uses internal `.lock().unwrap()`.
// All hand-written core crates (nythe-domain, nythe-net, nythe-storage, nythe-engine) enforce `#![forbid(unsafe_code)]`
// and `#![deny(clippy::unwrap_used, clippy::expect_used)]`.
#![allow(
    unsafe_op_in_unsafe_fn,
    clippy::all,
    clippy::unwrap_used,
    clippy::expect_used
)]

use std::sync::Arc;

use nythe_domain::{
    ActivityPollOutcome, AliasActivityEvent, AliasCardStyle, AliasFilter, AliasFormat, AliasSort,
    AppIconChoice, BlocklistType, CreateAliasStyle, DomainHealth, HygieneIssueKind,
    NoticeBlockKind, PauseUnit, RuleAction, RuleCondition, RuleDraft, RuleDryRunInput,
    SecretString, SnackbarStyle, SubscriptionUrgency, ThemeMode, ThemePalette, WildcardDelimiter,
    build_send_from_alias_address, check_rule_conflicts,
    decode_trackers_report as domain_decode_trackers_report,
    format_send_from_alias as domain_format_send_from_alias,
    validate_new_password as domain_validate_new_password, validate_pgp_public_key_armor,
};
use nythe_engine::{
    AccessKeySnapshot, AccountSettingsSnapshot, AlertPrefsSnapshot, AliasContactSnapshot,
    AliasImportResultSnapshot, AliasImportSkipSnapshot, AliasRowSnapshot, AnnouncementSnapshot,
    AppSnapshot, AppTab, AuthUiMode, BlocklistItemSnapshot, CustomDomainOptionSnapshot,
    CustomDomainSnapshot, DailyStatBucketSnapshot, DefaultsSnapshot, DeliveryLogSnapshot,
    DnsConfigSnapshot, DnsRecordCheckSnapshot, DnsVerifyResultSnapshot, DomainTrafficSnapshot,
    EngineCommand, EngineObserver, HygieneAuditSnapshot, HygieneIssueSnapshot, LogFileSnapshot,
    MailSection, NoticeBlockSnapshot, NytheEngine, PasskeyCredentialSnapshot, RecipientSnapshot,
    RuleActionSnapshot, RuleConditionSnapshot, RuleDryRunMatchSnapshot, RuleSnapshot,
    SessionKindUi, SnackbarSnapshot, StatsSnapshot, SubscriptionSnapshot, TotpSetupSnapshot,
    UiPrefsSnapshot, UpdateCheckSnapshot, WildcardDomainInfoSnapshot,
};

include!(concat!(
    env!("OUT_DIR"),
    "/uniffi_bindgen_kotlin_jni.uniffi.rs"
));

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiAppTab {
    Stats,
    Mail,
    Aliases,
    Rules,
    Settings,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiMailSection {
    Recipients,
    Domains,
    Blocklist,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiDomainHealth {
    OwnerMissing,
    MxMissing,
    SendMissing,
    FullyVerified,
    Disabled,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiBlocklistType {
    Email,
    Domain,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiSessionKind {
    SignedOut,
    FullWeb,
    AccessKeyApi,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiAuthMode {
    EmailPassword,
    AccessKey,
    TotpChallenge,
    PasswordReset,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiAliasFilter {
    All,
    Active,
    Paused,
    Pinned,
    Trash,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiAliasSort {
    Newest,
    Oldest,
    NameAsc,
    NameDesc,
    MostActive,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiAliasFormat {
    Words,
    Random,
    Uuid,
    Custom,
    Wildcard,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiWildcardDelimiter {
    Plus,
    Dot,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiPauseUnit {
    Hours,
    Days,
    Weeks,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiThemeMode {
    Amoled,
    Dark,
    Light,
    System,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiThemePalette {
    Obsidian,
    Sapphire,
    IznikTile,
    PureMono,
    Botanical,
    MaterialYou,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiAliasCardStyle {
    AirlockKeycard,
    SideRailPro,
    SplitCapsule,
    ActionDock,
    Terminal,
    CompactRibbon,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiSnackbarStyle {
    FloatingPill,
    TopBanner,
    SplitCard,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiCreateAliasStyle {
    AirlockPreview,
    Express3Mode,
    ComposerDeck,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiAppIconChoice {
    ClassicBlueRed,
    Turquoise,
    Monochrome,
    LightMinimal,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiNoticeBlockKind {
    Heading,
    Paragraph,
    Bullet,
    Link,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiSubscriptionUrgency {
    Normal,
    Warning30d,
    Critical7d,
    Expired,
    Terminated,
    Outage,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiHygieneIssueKind {
    SpamMagnet,
    Dormant,
    DomainIssue,
    RecipientNoPgp,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAliasRow {
    pub id: String,
    pub email: String,
    pub masked_email: String,
    pub local_part: String,
    pub domain: String,
    pub note: String,
    pub recipients: String,
    pub from_name: String,
    pub enabled: bool,
    pub pinned: bool,
    pub paused: bool,
    pub paused_until_iso: String,
    pub deleted: bool,
    pub wildcard: bool,
    pub origin: i32,
    pub is_custom_domain: bool,
    pub domain_issue: bool,
    pub can_forget_permanently: bool,
    pub forwards: i64,
    pub blocks: i64,
    pub replies: i64,
    pub sends: i64,
    pub created_at_epoch: i64,
    pub label_color: u8,
    pub label_tags: Vec<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiCustomDomainOption {
    pub id: String,
    pub name: String,
    pub enabled: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDefaults {
    pub default_domain: String,
    pub built_in_domains: Vec<String>,
    pub custom_domains: Vec<FfiCustomDomainOption>,
    pub default_recipient: String,
    pub verified_recipients: Vec<String>,
    pub default_alias_format: FfiAliasFormat,
    pub default_from_name: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRecipient {
    pub id: String,
    pub email: String,
    pub is_active: bool,
    pub has_pgp_key: bool,
    pub pgp_key_hash: String,
    pub pgp_enabled: bool,
    pub pgp_inline: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiCustomDomain {
    pub id: String,
    pub name: String,
    pub description: String,
    pub recipient: String,
    pub from_name: String,
    pub enabled: bool,
    pub catch_all: bool,
    pub create_alias: bool,
    pub health: FfiDomainHealth,
    pub owner_verified: bool,
    pub mx_verified: bool,
    pub send_verified: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDnsConfig {
    pub verify: String,
    pub domain: String,
    pub dkim_selectors: Vec<String>,
    pub mx_hosts: Vec<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDnsRecordCheck {
    pub name: String,
    pub passed: bool,
    pub error: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDnsVerifyResult {
    pub domain_id: String,
    pub all_passed: bool,
    pub message: String,
    pub checks: Vec<FfiDnsRecordCheck>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiBlocklistItem {
    pub id: String,
    pub item_type: FfiBlocklistType,
    pub value: String,
    pub blocked: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDeliveryLog {
    pub id: String,
    pub created_at_iso: String,
    pub attempted_at_iso: String,
    pub log_type: String,
    pub from: String,
    pub destination: String,
    pub message: String,
    pub status: String,
    pub remote_mta: String,
    pub diagnosis_code: String,
    pub diagnosis_title: String,
    pub diagnosis_summary: String,
    pub diagnosis_action: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAccountSettings {
    pub has_loaded: bool,
    pub domain: String,
    pub recipient: String,
    pub from_name: String,
    pub alias_format: FfiAliasFormat,
    pub log_issues: bool,
    pub remove_header: bool,
    pub list_unsubscribe_behaviour: i32,
    pub block_trackers: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRuleCondition {
    pub cond_type: String,
    pub match_mode: String,
    pub values: Vec<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRuleAction {
    pub action_type: String,
    pub value: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRuleDraft {
    pub name: String,
    pub operator: String,
    pub conditions: Vec<FfiRuleCondition>,
    pub actions: Vec<FfiRuleAction>,
    pub forwards: bool,
    pub replies: bool,
    pub sends: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRule {
    pub id: String,
    pub name: String,
    pub order: i32,
    pub operator: String,
    pub conditions: Vec<FfiRuleCondition>,
    pub actions: Vec<FfiRuleAction>,
    pub forwards: bool,
    pub replies: bool,
    pub sends: bool,
    pub active: bool,
    pub applied: i64,
    pub invalid_recipients: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRuleDryRunInput {
    pub sender: String,
    pub sender_name: String,
    pub subject: String,
    pub alias: String,
    pub alias_description: String,
    pub destination: String,
    pub direction: String,
    pub is_mailing_list: bool,
    pub has_attachments: bool,
    pub alias_is_wildcard: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRuleDryRunMatch {
    pub rule_id: String,
    pub rule_name: String,
    pub matched: bool,
    pub stopped_processing: bool,
    pub actions_summary: Vec<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAccessKey {
    pub id: String,
    pub name: String,
    pub created_at_iso: String,
    pub expires_at_iso: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiTotpSetup {
    pub secret: String,
    pub account: String,
    pub uri: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDailyStatBucket {
    pub day_label: String,
    pub date_iso: String,
    pub forwards: i64,
    pub blocks: i64,
    pub replies: i64,
    pub sends: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDomainTraffic {
    pub domain: String,
    pub alias_count: u32,
    pub forwards: i64,
    pub blocks: i64,
    pub total: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiStats {
    pub has_server_stats: bool,
    pub aliases_count: i64,
    pub total_90d_forwards: i64,
    pub total_90d_blocks: i64,
    pub total_90d_replies: i64,
    pub total_90d_sends: i64,
    pub total_7d_forwards: i64,
    pub total_7d_blocks: i64,
    pub total_7d_replies: i64,
    pub total_7d_sends: i64,
    pub daily_7d: Vec<FfiDailyStatBucket>,
    pub domain_breakdown: Vec<FfiDomainTraffic>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiHygieneIssue {
    pub kind: FfiHygieneIssueKind,
    pub target_id: String,
    pub title: String,
    pub detail: String,
    pub count: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiHygieneAudit {
    pub total_issues: u32,
    pub spam_magnets: Vec<FfiHygieneIssue>,
    pub dormant_aliases: Vec<FfiHygieneIssue>,
    pub domain_issues: Vec<FfiHygieneIssue>,
    pub recipients_without_pgp: Vec<FfiHygieneIssue>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiNoticeBlock {
    pub kind: FfiNoticeBlockKind,
    pub text: String,
    pub url: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAnnouncement {
    pub id: String,
    pub title: String,
    pub date_label: String,
    pub category: String,
    pub excerpt: String,
    pub body: String,
    pub blocks: Vec<FfiNoticeBlock>,
    pub link: String,
    pub is_read: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiFormattedReverseAlias {
    pub address: String,
    pub local_part: String,
    pub encoded_target: String,
    pub domain: String,
    pub formatted_with_name: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAliasImportSkip {
    pub row: u32,
    pub alias: String,
    pub reason: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAliasImportResult {
    pub message: String,
    pub count: u32,
    pub skipped: Vec<FfiAliasImportSkip>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiLogFile {
    pub log_id: String,
    pub content: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiRemovedTracker {
    pub domain: String,
    pub element: String,
    pub element_label: String,
    pub reason: String,
    pub reason_label: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiTrackersReport {
    pub total: u32,
    pub trackers: Vec<FfiRemovedTracker>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiUpdateCheck {
    pub is_checking: bool,
    pub is_update_available: bool,
    pub current_version: String,
    pub latest_version: String,
    pub tag: String,
    pub release_url: String,
    pub published_at: String,
    pub changelog: String,
    pub error_message: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiPasskeyCredential {
    pub id: String,
    pub created_at_iso: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiWildcardDomainInfo {
    pub domain: String,
    pub count: u32,
    pub limit: u32,
    pub delimiters_used: Vec<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAliasContact {
    pub id: String,
    pub alias_id: String,
    pub target_email: String,
    pub display_name: String,
    pub reverse_address: String,
    pub last_used_iso: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiUiPrefs {
    pub theme_mode: FfiThemeMode,
    pub theme_palette: FfiThemePalette,
    pub app_icon: FfiAppIconChoice,
    pub app_lock_enabled: bool,
    pub screenshot_protection: bool,
    pub reduced_motion: bool,
    pub alias_card_style: FfiAliasCardStyle,
    pub show_recessed_copy_bar: bool,
    pub show_card_telemetry_bar: bool,
    pub snackbar_style: FfiSnackbarStyle,
    pub create_alias_style: FfiCreateAliasStyle,
    pub privacy_mask_enabled: bool,
    pub auto_clear_clipboard_enabled: bool,
    pub auto_clear_clipboard_seconds: u32,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAlertPrefs {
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

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAliasActivityEvent {
    pub alias_id: String,
    pub alias_email: String,
    pub alias_note: String,
    pub new_forwards: i64,
    pub new_blocks: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiActivityPollOutcome {
    pub baseline_initialized: bool,
    pub events: Vec<FfiAliasActivityEvent>,
    pub checked_aliases: u32,
    pub hide_details: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiSubscription {
    pub account_id: String,
    pub sub_type: String,
    pub status: String,
    pub tier: String,
    pub active_until_iso: String,
    pub outage: bool,
    pub terminated: bool,
    pub terminated_at_iso: String,
    pub plan_label: String,
    pub status_label: String,
    pub formatted_expiry: String,
    pub days_remaining: i64,
    pub urgency: FfiSubscriptionUrgency,
    pub should_warn_14d: bool,
    pub should_warn_3d: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiSnackbar {
    pub id: u64,
    pub message: String,
    pub is_error: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiAppSnapshot {
    pub session_kind: FfiSessionKind,
    pub auth_mode: FfiAuthMode,
    pub server_url: String,
    pub user_email: String,
    pub totp_enabled: bool,
    pub has_password: bool,
    pub awaiting_email_verification: bool,
    pub subscription: Option<FfiSubscription>,
    pub active_tab: FfiAppTab,
    pub active_mail_section: FfiMailSection,
    pub is_busy: bool,
    pub is_refreshing: bool,
    pub search_query: String,
    pub active_filter: FfiAliasFilter,
    pub active_sort: FfiAliasSort,
    pub total_aliases: u32,
    pub active_count: u32,
    pub paused_count: u32,
    pub pinned_count: u32,
    pub trash_count: u32,
    pub visible_aliases: Vec<FfiAliasRow>,
    pub widget_aliases: Vec<FfiAliasRow>,
    pub selected_alias_id: Option<String>,
    pub selected_alias: Option<FfiAliasRow>,
    pub selected_bulk_ids: Vec<String>,
    pub alias_contacts: Vec<FfiAliasContact>,
    pub defaults: FfiDefaults,
    pub wildcard_domain_info: Option<FfiWildcardDomainInfo>,
    pub recipients: Vec<FfiRecipient>,
    pub domains: Vec<FfiCustomDomain>,
    pub dns_config: FfiDnsConfig,
    pub last_dns_verify: Option<FfiDnsVerifyResult>,
    pub blocklist: Vec<FfiBlocklistItem>,
    pub delivery_logs: Vec<FfiDeliveryLog>,
    pub active_log_file: Option<FfiLogFile>,
    pub account_settings: FfiAccountSettings,
    pub rules: Vec<FfiRule>,
    pub rule_dry_run_results: Vec<FfiRuleDryRunMatch>,
    pub access_keys: Vec<FfiAccessKey>,
    pub last_created_access_key: Option<String>,
    pub credentials: Vec<FfiPasskeyCredential>,
    pub pending_totp_setup: Option<FfiTotpSetup>,
    pub last_totp_backup: Option<String>,
    pub pending_delete_account_otp: Option<String>,
    pub announcements: Vec<FfiAnnouncement>,
    pub unread_notices_count: u32,
    pub last_exported_csv: Option<String>,
    pub last_import_result: Option<FfiAliasImportResult>,
    pub update_check: Option<FfiUpdateCheck>,
    pub stats: FfiStats,
    pub hygiene_audit: FfiHygieneAudit,
    pub ui_prefs: FfiUiPrefs,
    pub alert_prefs: FfiAlertPrefs,
    pub last_created_alias_email: Option<String>,
    pub error_banner: Option<String>,
    pub snackbar: Option<FfiSnackbar>,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiCommand {
    Initialize,
    SetAuthMode {
        mode: FfiAuthMode,
    },
    CheckServerHealth {
        server_url: String,
    },
    SignInEmail {
        server_url: String,
        email: String,
        password: String,
        remember: bool,
    },
    SubmitTotp {
        code: String,
    },
    CancelTotp,
    SignInAccessKey {
        server_url: String,
        access_key: String,
    },
    InitiatePasswordReset {
        server_url: String,
        email: String,
    },
    ConfirmPasswordReset {
        server_url: String,
        token: String,
        new_password: String,
    },
    RefreshAliases,
    RefreshAlias {
        alias_id: String,
    },
    SetSearchQuery {
        query: String,
    },
    SetAliasFilter {
        filter: FfiAliasFilter,
    },
    SetAliasSort {
        sort: FfiAliasSort,
    },
    OpenAliasDetail {
        alias_id: String,
    },
    CloseAliasDetail,
    CreateAlias {
        domain: String,
        is_custom_domain: bool,
        format: FfiAliasFormat,
        enabled: bool,
        description: String,
        recipients: String,
        from_name: String,
        local_part: String,
        wildcard_local_part: String,
        wildcard_delimiter: FfiWildcardDelimiter,
    },
    ClearLastCreatedAlias,
    EditAlias {
        alias_id: String,
        description: String,
        enabled: bool,
        recipients: String,
        from_name: String,
    },
    ToggleAliasEnabled {
        alias_id: String,
    },
    ToggleAliasPinned {
        alias_id: String,
    },
    PauseAlias {
        alias_id: String,
        value: u32,
        unit: FfiPauseUnit,
    },
    UnpauseAlias {
        alias_id: String,
    },
    DeleteAlias {
        alias_id: String,
    },
    RestoreAlias {
        alias_id: String,
    },
    ForgetAliasPermanently {
        alias_id: String,
    },
    ToggleBulkSelect {
        alias_id: String,
    },
    SelectAllVisibleBulk,
    ClearBulkSelection,
    BulkEnable {
        enabled: bool,
    },
    BulkPin {
        pinned: bool,
    },
    BulkDelete,
    BulkRestore,
    BulkForget,
    BulkPause {
        value: u32,
        unit: FfiPauseUnit,
    },
    SetMailSection {
        section: FfiMailSection,
    },
    RefreshRecipients,
    AddRecipient {
        email: String,
    },
    SendRecipientOtp {
        recipient_id: String,
    },
    ActivateRecipient {
        recipient_id: String,
        otp: String,
    },
    UpdateRecipientPgp {
        recipient_id: String,
        pgp_key: String,
        pgp_enabled: bool,
        pgp_inline: bool,
    },
    DeleteRecipient {
        recipient_id: String,
        replacement_recipients: String,
    },
    RefreshDomains,
    AddDomain {
        name: String,
    },
    UpdateDomain {
        domain_id: String,
        description: String,
        recipient: String,
        from_name: String,
        enabled: bool,
        catch_all: bool,
        create_alias: bool,
    },
    VerifyDomainDns {
        domain_id: String,
    },
    ClearLastDnsVerify,
    DeleteDomain {
        domain_id: String,
    },
    RefreshBlocklist,
    AddBlocklistItem {
        item_type: FfiBlocklistType,
        value: String,
    },
    DeleteBlocklistItem {
        item_id: String,
    },
    RefreshDeliveryLogs,
    ClearDeliveryLogs,
    FetchLogFile {
        log_id: String,
    },
    ClearLogFile,
    RefreshAccountSettings,
    UpdateDefaultDomain {
        domain: String,
    },
    UpdateDefaultRecipient {
        recipient: String,
    },
    UpdateDefaultAliasFormat {
        format: FfiAliasFormat,
    },
    UpdateDefaultFromName {
        from_name: String,
    },
    UpdateBlockTrackers {
        enabled: bool,
    },
    UpdateRemoveHeader {
        enabled: bool,
    },
    UpdateLogIssues {
        enabled: bool,
    },
    UpdateListUnsubscribeBehaviour {
        behaviour: i32,
    },
    RefreshRules,
    CreateRule {
        draft: FfiRuleDraft,
    },
    UpdateRule {
        rule_id: String,
        draft: FfiRuleDraft,
    },
    ToggleRuleActive {
        rule_id: String,
        active: bool,
    },
    MoveRule {
        rule_id: String,
        move_up: bool,
    },
    DeleteRule {
        rule_id: String,
    },
    RunRuleDryRun {
        input: FfiRuleDryRunInput,
    },
    ClearRuleDryRun,
    RefreshAccessKeys,
    CreateAccessKey {
        name: String,
        expires_at: String,
    },
    ClearLastCreatedAccessKey,
    DeleteAccessKey {
        key_id: String,
    },
    StartTotpEnable,
    ConfirmTotpEnable {
        otp: String,
    },
    CancelTotpEnable,
    ClearTotpBackup,
    DisableTotp {
        otp: String,
    },
    ChangePassword {
        old_password: String,
        new_password: String,
    },
    ChangeAccountEmail {
        current_password: String,
        new_email: String,
    },
    SendAccountEmailOtp,
    VerifyAccountEmailOtp {
        otp: String,
    },
    RefreshAnnouncements,
    MarkNoticeRead {
        notice_id: String,
    },
    MarkAllNoticesRead,
    ExportAliasesCsv,
    ClearExportedCsv,
    ImportAliasesCsv {
        csv_bytes: Vec<u8>,
    },
    ClearImportResult,
    CheckAppUpdate {
        manifest_url: String,
        current_version: String,
    },
    ClearUpdateCheck,
    FetchWildcardDomainInfo {
        domain: String,
    },
    ClearWildcardDomainInfo,
    RefreshCredentials,
    DeleteCredential {
        credential_id: String,
    },
    RequestAccountDeletion {
        current_password: Option<String>,
    },
    CancelAccountDeletion,
    ConfirmAccountDeletion {
        otp: String,
    },
    RefreshStats,
    SaveAliasContact {
        alias_id: String,
        target_email: String,
        display_name: String,
    },
    DeleteAliasContact {
        contact_id: String,
    },
    SetUiPreferences {
        theme_mode: FfiThemeMode,
        theme_palette: FfiThemePalette,
        app_icon: FfiAppIconChoice,
        app_lock_enabled: bool,
        screenshot_protection: bool,
        reduced_motion: bool,
        alias_card_style: FfiAliasCardStyle,
        show_recessed_copy_bar: bool,
        show_card_telemetry_bar: bool,
        snackbar_style: FfiSnackbarStyle,
        create_alias_style: FfiCreateAliasStyle,
        privacy_mask_enabled: bool,
        auto_clear_clipboard_enabled: bool,
        auto_clear_clipboard_seconds: u32,
    },
    SetAlertPreferences {
        enabled: bool,
        interval_minutes: u32,
        pinned_only: bool,
        notify_forwards: bool,
        notify_blocks: bool,
        notify_bounces: bool,
        notify_service_notices: bool,
        spam_burst_only: bool,
        hide_alias_in_notification: bool,
        subscription_expiry_reminder: bool,
    },
    SetAliasLabel {
        alias_id: String,
        color_index: u8,
        tags: Vec<String>,
    },
    SwitchTab {
        tab: FfiAppTab,
    },
    SignOut,
    DismissBanner,
    DismissSnackbar,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum FfiInitError {
    #[error("Engine initialization failed: {reason}")]
    Failed { reason: String },
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum FfiValidationError {
    #[error("{reason}")]
    Invalid { reason: String },
}

#[uniffi::export(callback_interface)]
pub trait StateObserver: Send + Sync {
    fn on_state_changed(&self, snapshot: FfiAppSnapshot);
}

struct ObserverBridge {
    inner: Box<dyn StateObserver>,
}

impl EngineObserver for ObserverBridge {
    fn on_state_changed(&self, snapshot: AppSnapshot) {
        self.inner.on_state_changed(snapshot.into());
    }
}

#[derive(uniffi::Object)]
pub struct NytheEngineHandle {
    engine: Arc<NytheEngine>,
    runtime: tokio::runtime::Runtime,
}

#[uniffi::export]
impl NytheEngineHandle {
    #[uniffi::constructor]
    pub fn open(db_path: String, dek_bytes: Vec<u8>) -> Result<Arc<Self>, FfiInitError> {
        let runtime = tokio::runtime::Builder::new_multi_thread()
            .worker_threads(2)
            .enable_all()
            .build()
            .map_err(|e| FfiInitError::Failed {
                reason: e.to_string(),
            })?;
        let engine = NytheEngine::open(&db_path, &dek_bytes)
            .map_err(|reason| FfiInitError::Failed { reason })?;
        Ok(Arc::new(Self {
            engine: Arc::new(engine),
            runtime,
        }))
    }

    pub fn current_state(&self) -> FfiAppSnapshot {
        self.engine.current_state().into()
    }

    pub fn subscribe(&self, observer: Box<dyn StateObserver>) {
        self.engine
            .subscribe(Arc::new(ObserverBridge { inner: observer }));
    }

    pub fn rotate_dek(&self, dek_bytes: Vec<u8>) -> Result<(), FfiInitError> {
        self.engine
            .rotate_dek(&dek_bytes)
            .map_err(|reason| FfiInitError::Failed { reason })
    }

    /// Synchronous entrypoint invoked from Kotlin's `Dispatchers.IO` thread.
    /// `runtime.block_on(...)` polls the top-level command future exclusively on the calling
    /// JVM thread so JNI callbacks always see Android ART's App ClassLoader and never hit
    /// native-thread `FindClass` boot-classloader failures.
    pub fn dispatch(&self, command: FfiCommand) {
        self.runtime.block_on(self.engine.dispatch(command.into()));
    }

    /// Background-safe alias activity poll invoked from `AliasActivityJobService` or Settings.
    pub fn poll_alias_activity(&self) -> Result<FfiActivityPollOutcome, FfiValidationError> {
        self.runtime
            .block_on(self.engine.poll_alias_activity())
            .map(Into::into)
            .map_err(|reason| FfiValidationError::Invalid { reason })
    }
}

#[uniffi::export]
pub fn nythe_core_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

#[uniffi::export]
pub fn build_send_from_alias(
    alias_email: String,
    target_email: String,
) -> Result<String, FfiValidationError> {
    build_send_from_alias_address(&alias_email, &target_email).map_err(|e| {
        FfiValidationError::Invalid {
            reason: e.to_string(),
        }
    })
}

#[uniffi::export]
pub fn format_send_from_alias(
    alias_email: String,
    is_wildcard: bool,
    wildcard_prefix: String,
    target_email: String,
    from_name: String,
) -> Result<FfiFormattedReverseAlias, FfiValidationError> {
    let formatted = domain_format_send_from_alias(
        &alias_email,
        is_wildcard,
        &wildcard_prefix,
        &target_email,
        &from_name,
    )
    .map_err(|e| FfiValidationError::Invalid {
        reason: e.to_string(),
    })?;
    Ok(FfiFormattedReverseAlias {
        address: formatted.address,
        local_part: formatted.local_part,
        encoded_target: formatted.encoded_target,
        domain: formatted.domain,
        formatted_with_name: formatted.formatted_with_name,
    })
}

#[uniffi::export]
pub fn validate_new_password(raw: String) -> Result<(), FfiValidationError> {
    domain_validate_new_password(&raw).map_err(|e| FfiValidationError::Invalid {
        reason: e.to_string(),
    })
}

#[uniffi::export]
pub fn validate_pgp_key(raw: String) -> Result<(), FfiValidationError> {
    validate_pgp_public_key_armor(&raw).map_err(|e| FfiValidationError::Invalid {
        reason: e.to_string(),
    })
}

#[uniffi::export]
pub fn preview_rule_conflicts(draft: FfiRuleDraft) -> Vec<String> {
    check_rule_conflicts(&draft.into())
}

#[uniffi::export]
pub fn decode_trackers_report(raw_input: String) -> Result<FfiTrackersReport, FfiValidationError> {
    let report =
        domain_decode_trackers_report(&raw_input).map_err(|e| FfiValidationError::Invalid {
            reason: e.to_string(),
        })?;
    Ok(FfiTrackersReport {
        total: report.total,
        trackers: report
            .trackers
            .into_iter()
            .map(|t| FfiRemovedTracker {
                domain: t.domain,
                element: t.element,
                element_label: t.element_label,
                reason: t.reason,
                reason_label: t.reason_label,
            })
            .collect(),
    })
}

impl From<AppTab> for FfiAppTab {
    fn from(v: AppTab) -> Self {
        match v {
            AppTab::Stats => Self::Stats,
            AppTab::Mail => Self::Mail,
            AppTab::Aliases => Self::Aliases,
            AppTab::Rules => Self::Rules,
            AppTab::Settings => Self::Settings,
        }
    }
}

impl From<FfiAppTab> for AppTab {
    fn from(v: FfiAppTab) -> Self {
        match v {
            FfiAppTab::Stats => Self::Stats,
            FfiAppTab::Mail => Self::Mail,
            FfiAppTab::Aliases => Self::Aliases,
            FfiAppTab::Rules => Self::Rules,
            FfiAppTab::Settings => Self::Settings,
        }
    }
}

impl From<MailSection> for FfiMailSection {
    fn from(v: MailSection) -> Self {
        match v {
            MailSection::Recipients => Self::Recipients,
            MailSection::Domains => Self::Domains,
            MailSection::Blocklist => Self::Blocklist,
        }
    }
}

impl From<FfiMailSection> for MailSection {
    fn from(v: FfiMailSection) -> Self {
        match v {
            FfiMailSection::Recipients => Self::Recipients,
            FfiMailSection::Domains => Self::Domains,
            FfiMailSection::Blocklist => Self::Blocklist,
        }
    }
}

impl From<DomainHealth> for FfiDomainHealth {
    fn from(v: DomainHealth) -> Self {
        match v {
            DomainHealth::OwnerMissing => Self::OwnerMissing,
            DomainHealth::MxMissing => Self::MxMissing,
            DomainHealth::SendMissing => Self::SendMissing,
            DomainHealth::FullyVerified => Self::FullyVerified,
            DomainHealth::Disabled => Self::Disabled,
        }
    }
}

impl From<BlocklistType> for FfiBlocklistType {
    fn from(v: BlocklistType) -> Self {
        match v {
            BlocklistType::Email => Self::Email,
            BlocklistType::Domain => Self::Domain,
        }
    }
}

impl From<FfiBlocklistType> for BlocklistType {
    fn from(v: FfiBlocklistType) -> Self {
        match v {
            FfiBlocklistType::Email => Self::Email,
            FfiBlocklistType::Domain => Self::Domain,
        }
    }
}

impl From<SessionKindUi> for FfiSessionKind {
    fn from(v: SessionKindUi) -> Self {
        match v {
            SessionKindUi::SignedOut => Self::SignedOut,
            SessionKindUi::FullWeb => Self::FullWeb,
            SessionKindUi::AccessKeyApi => Self::AccessKeyApi,
        }
    }
}

impl From<AuthUiMode> for FfiAuthMode {
    fn from(v: AuthUiMode) -> Self {
        match v {
            AuthUiMode::EmailPassword => Self::EmailPassword,
            AuthUiMode::AccessKey => Self::AccessKey,
            AuthUiMode::TotpChallenge => Self::TotpChallenge,
            AuthUiMode::PasswordReset => Self::PasswordReset,
        }
    }
}

impl From<FfiAuthMode> for AuthUiMode {
    fn from(v: FfiAuthMode) -> Self {
        match v {
            FfiAuthMode::EmailPassword => Self::EmailPassword,
            FfiAuthMode::AccessKey => Self::AccessKey,
            FfiAuthMode::TotpChallenge => Self::TotpChallenge,
            FfiAuthMode::PasswordReset => Self::PasswordReset,
        }
    }
}

impl From<AliasFilter> for FfiAliasFilter {
    fn from(v: AliasFilter) -> Self {
        match v {
            AliasFilter::All => Self::All,
            AliasFilter::Active => Self::Active,
            AliasFilter::Paused => Self::Paused,
            AliasFilter::Pinned => Self::Pinned,
            AliasFilter::Trash => Self::Trash,
        }
    }
}

impl From<FfiAliasFilter> for AliasFilter {
    fn from(v: FfiAliasFilter) -> Self {
        match v {
            FfiAliasFilter::All => Self::All,
            FfiAliasFilter::Active => Self::Active,
            FfiAliasFilter::Paused => Self::Paused,
            FfiAliasFilter::Pinned => Self::Pinned,
            FfiAliasFilter::Trash => Self::Trash,
        }
    }
}

impl From<AliasSort> for FfiAliasSort {
    fn from(v: AliasSort) -> Self {
        match v {
            AliasSort::Newest => Self::Newest,
            AliasSort::Oldest => Self::Oldest,
            AliasSort::NameAsc => Self::NameAsc,
            AliasSort::NameDesc => Self::NameDesc,
            AliasSort::MostActive => Self::MostActive,
        }
    }
}

impl From<FfiAliasSort> for AliasSort {
    fn from(v: FfiAliasSort) -> Self {
        match v {
            FfiAliasSort::Newest => Self::Newest,
            FfiAliasSort::Oldest => Self::Oldest,
            FfiAliasSort::NameAsc => Self::NameAsc,
            FfiAliasSort::NameDesc => Self::NameDesc,
            FfiAliasSort::MostActive => Self::MostActive,
        }
    }
}

impl From<AliasFormat> for FfiAliasFormat {
    fn from(v: AliasFormat) -> Self {
        match v {
            AliasFormat::Words => Self::Words,
            AliasFormat::Random => Self::Random,
            AliasFormat::Uuid => Self::Uuid,
            AliasFormat::Custom => Self::Custom,
            AliasFormat::Wildcard => Self::Wildcard,
        }
    }
}

impl From<FfiAliasFormat> for AliasFormat {
    fn from(v: FfiAliasFormat) -> Self {
        match v {
            FfiAliasFormat::Words => Self::Words,
            FfiAliasFormat::Random => Self::Random,
            FfiAliasFormat::Uuid => Self::Uuid,
            FfiAliasFormat::Custom => Self::Custom,
            FfiAliasFormat::Wildcard => Self::Wildcard,
        }
    }
}

impl From<FfiWildcardDelimiter> for WildcardDelimiter {
    fn from(v: FfiWildcardDelimiter) -> Self {
        match v {
            FfiWildcardDelimiter::Plus => Self::Plus,
            FfiWildcardDelimiter::Dot => Self::Dot,
        }
    }
}

impl From<FfiPauseUnit> for PauseUnit {
    fn from(v: FfiPauseUnit) -> Self {
        match v {
            FfiPauseUnit::Hours => Self::Hours,
            FfiPauseUnit::Days => Self::Days,
            FfiPauseUnit::Weeks => Self::Weeks,
        }
    }
}

impl From<ThemeMode> for FfiThemeMode {
    fn from(v: ThemeMode) -> Self {
        match v {
            ThemeMode::Amoled => Self::Amoled,
            ThemeMode::Dark => Self::Dark,
            ThemeMode::Light => Self::Light,
            ThemeMode::System => Self::System,
        }
    }
}

impl From<FfiThemeMode> for ThemeMode {
    fn from(v: FfiThemeMode) -> Self {
        match v {
            FfiThemeMode::Amoled => Self::Amoled,
            FfiThemeMode::Dark => Self::Dark,
            FfiThemeMode::Light => Self::Light,
            FfiThemeMode::System => Self::System,
        }
    }
}

impl From<ThemePalette> for FfiThemePalette {
    fn from(v: ThemePalette) -> Self {
        match v {
            ThemePalette::Obsidian => Self::Obsidian,
            ThemePalette::Sapphire => Self::Sapphire,
            ThemePalette::IznikTile => Self::IznikTile,
            ThemePalette::PureMono => Self::PureMono,
            ThemePalette::Botanical => Self::Botanical,
            ThemePalette::MaterialYou => Self::MaterialYou,
        }
    }
}

impl From<FfiThemePalette> for ThemePalette {
    fn from(v: FfiThemePalette) -> Self {
        match v {
            FfiThemePalette::Obsidian => Self::Obsidian,
            FfiThemePalette::Sapphire => Self::Sapphire,
            FfiThemePalette::IznikTile => Self::IznikTile,
            FfiThemePalette::PureMono => Self::PureMono,
            FfiThemePalette::Botanical => Self::Botanical,
            FfiThemePalette::MaterialYou => Self::MaterialYou,
        }
    }
}

impl From<AliasCardStyle> for FfiAliasCardStyle {
    fn from(v: AliasCardStyle) -> Self {
        match v {
            AliasCardStyle::AirlockKeycard => Self::AirlockKeycard,
            AliasCardStyle::SideRailPro => Self::SideRailPro,
            AliasCardStyle::SplitCapsule => Self::SplitCapsule,
            AliasCardStyle::ActionDock => Self::ActionDock,
            AliasCardStyle::Terminal => Self::Terminal,
            AliasCardStyle::CompactRibbon => Self::CompactRibbon,
        }
    }
}

impl From<FfiAliasCardStyle> for AliasCardStyle {
    fn from(v: FfiAliasCardStyle) -> Self {
        match v {
            FfiAliasCardStyle::AirlockKeycard => Self::AirlockKeycard,
            FfiAliasCardStyle::SideRailPro => Self::SideRailPro,
            FfiAliasCardStyle::SplitCapsule => Self::SplitCapsule,
            FfiAliasCardStyle::ActionDock => Self::ActionDock,
            FfiAliasCardStyle::Terminal => Self::Terminal,
            FfiAliasCardStyle::CompactRibbon => Self::CompactRibbon,
        }
    }
}

impl From<SnackbarStyle> for FfiSnackbarStyle {
    fn from(v: SnackbarStyle) -> Self {
        match v {
            SnackbarStyle::FloatingPill => Self::FloatingPill,
            SnackbarStyle::TopBanner => Self::TopBanner,
            SnackbarStyle::SplitCard => Self::SplitCard,
        }
    }
}

impl From<FfiSnackbarStyle> for SnackbarStyle {
    fn from(v: FfiSnackbarStyle) -> Self {
        match v {
            FfiSnackbarStyle::FloatingPill => Self::FloatingPill,
            FfiSnackbarStyle::TopBanner => Self::TopBanner,
            FfiSnackbarStyle::SplitCard => Self::SplitCard,
        }
    }
}

impl From<CreateAliasStyle> for FfiCreateAliasStyle {
    fn from(v: CreateAliasStyle) -> Self {
        match v {
            CreateAliasStyle::AirlockPreview => Self::AirlockPreview,
            CreateAliasStyle::Express3Mode => Self::Express3Mode,
            CreateAliasStyle::ComposerDeck => Self::ComposerDeck,
        }
    }
}

impl From<FfiCreateAliasStyle> for CreateAliasStyle {
    fn from(v: FfiCreateAliasStyle) -> Self {
        match v {
            FfiCreateAliasStyle::AirlockPreview => Self::AirlockPreview,
            FfiCreateAliasStyle::Express3Mode => Self::Express3Mode,
            FfiCreateAliasStyle::ComposerDeck => Self::ComposerDeck,
        }
    }
}

impl From<NoticeBlockKind> for FfiNoticeBlockKind {
    fn from(v: NoticeBlockKind) -> Self {
        match v {
            NoticeBlockKind::Heading => Self::Heading,
            NoticeBlockKind::Paragraph => Self::Paragraph,
            NoticeBlockKind::Bullet => Self::Bullet,
            NoticeBlockKind::Link => Self::Link,
        }
    }
}

impl From<SubscriptionUrgency> for FfiSubscriptionUrgency {
    fn from(v: SubscriptionUrgency) -> Self {
        match v {
            SubscriptionUrgency::Normal => Self::Normal,
            SubscriptionUrgency::Warning30d => Self::Warning30d,
            SubscriptionUrgency::Critical7d => Self::Critical7d,
            SubscriptionUrgency::Expired => Self::Expired,
            SubscriptionUrgency::Terminated => Self::Terminated,
            SubscriptionUrgency::Outage => Self::Outage,
        }
    }
}

impl From<HygieneIssueKind> for FfiHygieneIssueKind {
    fn from(v: HygieneIssueKind) -> Self {
        match v {
            HygieneIssueKind::SpamMagnet => Self::SpamMagnet,
            HygieneIssueKind::Dormant => Self::Dormant,
            HygieneIssueKind::DomainIssue => Self::DomainIssue,
            HygieneIssueKind::RecipientNoPgp => Self::RecipientNoPgp,
        }
    }
}

impl From<AppIconChoice> for FfiAppIconChoice {
    fn from(v: AppIconChoice) -> Self {
        match v {
            AppIconChoice::ClassicBlueRed => Self::ClassicBlueRed,
            AppIconChoice::Turquoise => Self::Turquoise,
            AppIconChoice::Monochrome => Self::Monochrome,
            AppIconChoice::LightMinimal => Self::LightMinimal,
        }
    }
}

impl From<FfiAppIconChoice> for AppIconChoice {
    fn from(v: FfiAppIconChoice) -> Self {
        match v {
            FfiAppIconChoice::ClassicBlueRed => Self::ClassicBlueRed,
            FfiAppIconChoice::Turquoise => Self::Turquoise,
            FfiAppIconChoice::Monochrome => Self::Monochrome,
            FfiAppIconChoice::LightMinimal => Self::LightMinimal,
        }
    }
}

impl From<AliasRowSnapshot> for FfiAliasRow {
    fn from(v: AliasRowSnapshot) -> Self {
        Self {
            id: v.id,
            email: v.email,
            masked_email: v.masked_email,
            local_part: v.local_part,
            domain: v.domain,
            note: v.note,
            recipients: v.recipients,
            from_name: v.from_name,
            enabled: v.enabled,
            pinned: v.pinned,
            paused: v.paused,
            paused_until_iso: v.paused_until_iso,
            deleted: v.deleted,
            wildcard: v.wildcard,
            origin: v.origin,
            is_custom_domain: v.is_custom_domain,
            domain_issue: v.domain_issue,
            can_forget_permanently: v.can_forget_permanently,
            forwards: v.forwards,
            blocks: v.blocks,
            replies: v.replies,
            sends: v.sends,
            created_at_epoch: v.created_at_epoch,
            label_color: v.label_color,
            label_tags: v.label_tags,
        }
    }
}

impl From<CustomDomainOptionSnapshot> for FfiCustomDomainOption {
    fn from(v: CustomDomainOptionSnapshot) -> Self {
        Self {
            id: v.id,
            name: v.name,
            enabled: v.enabled,
        }
    }
}

impl From<DefaultsSnapshot> for FfiDefaults {
    fn from(v: DefaultsSnapshot) -> Self {
        Self {
            default_domain: v.default_domain,
            built_in_domains: v.built_in_domains,
            custom_domains: v.custom_domains.into_iter().map(Into::into).collect(),
            default_recipient: v.default_recipient,
            verified_recipients: v.verified_recipients,
            default_alias_format: v.default_alias_format.into(),
            default_from_name: v.default_from_name,
        }
    }
}

impl From<RecipientSnapshot> for FfiRecipient {
    fn from(v: RecipientSnapshot) -> Self {
        Self {
            id: v.id,
            email: v.email,
            is_active: v.is_active,
            has_pgp_key: v.has_pgp_key,
            pgp_key_hash: v.pgp_key_hash,
            pgp_enabled: v.pgp_enabled,
            pgp_inline: v.pgp_inline,
        }
    }
}

impl From<CustomDomainSnapshot> for FfiCustomDomain {
    fn from(v: CustomDomainSnapshot) -> Self {
        Self {
            id: v.id,
            name: v.name,
            description: v.description,
            recipient: v.recipient,
            from_name: v.from_name,
            enabled: v.enabled,
            catch_all: v.catch_all,
            create_alias: v.create_alias,
            health: v.health.into(),
            owner_verified: v.owner_verified,
            mx_verified: v.mx_verified,
            send_verified: v.send_verified,
        }
    }
}

impl From<DnsConfigSnapshot> for FfiDnsConfig {
    fn from(v: DnsConfigSnapshot) -> Self {
        Self {
            verify: v.verify,
            domain: v.domain,
            dkim_selectors: v.dkim_selectors,
            mx_hosts: v.mx_hosts,
        }
    }
}

impl From<DnsRecordCheckSnapshot> for FfiDnsRecordCheck {
    fn from(v: DnsRecordCheckSnapshot) -> Self {
        Self {
            name: v.name,
            passed: v.passed,
            error: v.error,
        }
    }
}

impl From<DnsVerifyResultSnapshot> for FfiDnsVerifyResult {
    fn from(v: DnsVerifyResultSnapshot) -> Self {
        Self {
            domain_id: v.domain_id,
            all_passed: v.all_passed,
            message: v.message,
            checks: v.checks.into_iter().map(Into::into).collect(),
        }
    }
}

impl From<BlocklistItemSnapshot> for FfiBlocklistItem {
    fn from(v: BlocklistItemSnapshot) -> Self {
        Self {
            id: v.id,
            item_type: v.item_type.into(),
            value: v.value,
            blocked: v.blocked,
        }
    }
}

impl From<DeliveryLogSnapshot> for FfiDeliveryLog {
    fn from(v: DeliveryLogSnapshot) -> Self {
        Self {
            id: v.id,
            created_at_iso: v.created_at_iso,
            attempted_at_iso: v.attempted_at_iso,
            log_type: v.log_type,
            from: v.from,
            destination: v.destination,
            message: v.message,
            status: v.status,
            remote_mta: v.remote_mta,
            diagnosis_code: v.diagnosis_code,
            diagnosis_title: v.diagnosis_title,
            diagnosis_summary: v.diagnosis_summary,
            diagnosis_action: v.diagnosis_action,
        }
    }
}

impl From<AccountSettingsSnapshot> for FfiAccountSettings {
    fn from(v: AccountSettingsSnapshot) -> Self {
        Self {
            has_loaded: v.has_loaded,
            domain: v.domain,
            recipient: v.recipient,
            from_name: v.from_name,
            alias_format: v.alias_format.into(),
            log_issues: v.log_issues,
            remove_header: v.remove_header,
            list_unsubscribe_behaviour: v.list_unsubscribe_behaviour,
            block_trackers: v.block_trackers,
        }
    }
}

impl From<DailyStatBucketSnapshot> for FfiDailyStatBucket {
    fn from(v: DailyStatBucketSnapshot) -> Self {
        Self {
            day_label: v.day_label,
            date_iso: v.date_iso,
            forwards: v.forwards,
            blocks: v.blocks,
            replies: v.replies,
            sends: v.sends,
        }
    }
}

impl From<DomainTrafficSnapshot> for FfiDomainTraffic {
    fn from(v: DomainTrafficSnapshot) -> Self {
        Self {
            domain: v.domain,
            alias_count: v.alias_count,
            forwards: v.forwards,
            blocks: v.blocks,
            total: v.total,
        }
    }
}

impl From<StatsSnapshot> for FfiStats {
    fn from(v: StatsSnapshot) -> Self {
        Self {
            has_server_stats: v.has_server_stats,
            aliases_count: v.aliases_count,
            total_90d_forwards: v.total_90d_forwards,
            total_90d_blocks: v.total_90d_blocks,
            total_90d_replies: v.total_90d_replies,
            total_90d_sends: v.total_90d_sends,
            total_7d_forwards: v.total_7d_forwards,
            total_7d_blocks: v.total_7d_blocks,
            total_7d_replies: v.total_7d_replies,
            total_7d_sends: v.total_7d_sends,
            daily_7d: v.daily_7d.into_iter().map(Into::into).collect(),
            domain_breakdown: v.domain_breakdown.into_iter().map(Into::into).collect(),
        }
    }
}

impl From<HygieneIssueSnapshot> for FfiHygieneIssue {
    fn from(v: HygieneIssueSnapshot) -> Self {
        Self {
            kind: v.kind.into(),
            target_id: v.target_id,
            title: v.title,
            detail: v.detail,
            count: v.count,
        }
    }
}

impl From<HygieneAuditSnapshot> for FfiHygieneAudit {
    fn from(v: HygieneAuditSnapshot) -> Self {
        Self {
            total_issues: v.total_issues,
            spam_magnets: v.spam_magnets.into_iter().map(Into::into).collect(),
            dormant_aliases: v.dormant_aliases.into_iter().map(Into::into).collect(),
            domain_issues: v.domain_issues.into_iter().map(Into::into).collect(),
            recipients_without_pgp: v
                .recipients_without_pgp
                .into_iter()
                .map(Into::into)
                .collect(),
        }
    }
}

impl From<NoticeBlockSnapshot> for FfiNoticeBlock {
    fn from(v: NoticeBlockSnapshot) -> Self {
        Self {
            kind: v.kind.into(),
            text: v.text,
            url: v.url,
        }
    }
}

impl From<AnnouncementSnapshot> for FfiAnnouncement {
    fn from(v: AnnouncementSnapshot) -> Self {
        Self {
            id: v.id,
            title: v.title,
            date_label: v.date_label,
            category: v.category,
            excerpt: v.excerpt,
            body: v.body,
            blocks: v.blocks.into_iter().map(Into::into).collect(),
            link: v.link,
            is_read: v.is_read,
        }
    }
}

impl From<AliasImportSkipSnapshot> for FfiAliasImportSkip {
    fn from(v: AliasImportSkipSnapshot) -> Self {
        Self {
            row: v.row,
            alias: v.alias,
            reason: v.reason,
        }
    }
}

impl From<AliasImportResultSnapshot> for FfiAliasImportResult {
    fn from(v: AliasImportResultSnapshot) -> Self {
        Self {
            message: v.message,
            count: v.count,
            skipped: v.skipped.into_iter().map(Into::into).collect(),
        }
    }
}

impl From<LogFileSnapshot> for FfiLogFile {
    fn from(v: LogFileSnapshot) -> Self {
        Self {
            log_id: v.log_id,
            content: v.content,
        }
    }
}

impl From<UpdateCheckSnapshot> for FfiUpdateCheck {
    fn from(v: UpdateCheckSnapshot) -> Self {
        Self {
            is_checking: v.is_checking,
            is_update_available: v.is_update_available,
            current_version: v.current_version,
            latest_version: v.latest_version,
            tag: v.tag,
            release_url: v.release_url,
            published_at: v.published_at,
            changelog: v.changelog,
            error_message: v.error_message,
        }
    }
}

impl From<UiPrefsSnapshot> for FfiUiPrefs {
    fn from(v: UiPrefsSnapshot) -> Self {
        Self {
            theme_mode: v.theme_mode.into(),
            theme_palette: v.theme_palette.into(),
            app_icon: v.app_icon.into(),
            app_lock_enabled: v.app_lock_enabled,
            screenshot_protection: v.screenshot_protection,
            reduced_motion: v.reduced_motion,
            alias_card_style: v.alias_card_style.into(),
            show_recessed_copy_bar: v.show_recessed_copy_bar,
            show_card_telemetry_bar: v.show_card_telemetry_bar,
            snackbar_style: v.snackbar_style.into(),
            create_alias_style: v.create_alias_style.into(),
            privacy_mask_enabled: v.privacy_mask_enabled,
            auto_clear_clipboard_enabled: v.auto_clear_clipboard_enabled,
            auto_clear_clipboard_seconds: v.auto_clear_clipboard_seconds,
        }
    }
}

impl From<AlertPrefsSnapshot> for FfiAlertPrefs {
    fn from(v: AlertPrefsSnapshot) -> Self {
        Self {
            enabled: v.enabled,
            interval_minutes: v.interval_minutes,
            pinned_only: v.pinned_only,
            notify_forwards: v.notify_forwards,
            notify_blocks: v.notify_blocks,
            notify_bounces: v.notify_bounces,
            notify_service_notices: v.notify_service_notices,
            spam_burst_only: v.spam_burst_only,
            hide_alias_in_notification: v.hide_alias_in_notification,
            subscription_expiry_reminder: v.subscription_expiry_reminder,
        }
    }
}

impl From<AliasActivityEvent> for FfiAliasActivityEvent {
    fn from(v: AliasActivityEvent) -> Self {
        Self {
            alias_id: v.alias_id,
            alias_email: v.alias_email,
            alias_note: v.alias_note,
            new_forwards: v.new_forwards,
            new_blocks: v.new_blocks,
        }
    }
}

impl From<ActivityPollOutcome> for FfiActivityPollOutcome {
    fn from(v: ActivityPollOutcome) -> Self {
        Self {
            baseline_initialized: v.baseline_initialized,
            events: v.events.into_iter().map(Into::into).collect(),
            checked_aliases: v.checked_aliases,
            hide_details: v.hide_details,
        }
    }
}

impl From<SubscriptionSnapshot> for FfiSubscription {
    fn from(v: SubscriptionSnapshot) -> Self {
        Self {
            account_id: v.account_id,
            sub_type: v.sub_type,
            status: v.status,
            tier: v.tier,
            active_until_iso: v.active_until_iso,
            outage: v.outage,
            terminated: v.terminated,
            terminated_at_iso: v.terminated_at_iso,
            plan_label: v.plan_label,
            status_label: v.status_label,
            formatted_expiry: v.formatted_expiry,
            days_remaining: v.days_remaining,
            urgency: v.urgency.into(),
            should_warn_14d: v.should_warn_14d,
            should_warn_3d: v.should_warn_3d,
        }
    }
}

impl From<SnackbarSnapshot> for FfiSnackbar {
    fn from(v: SnackbarSnapshot) -> Self {
        Self {
            id: v.id,
            message: v.message,
            is_error: v.is_error,
        }
    }
}

impl From<RuleConditionSnapshot> for FfiRuleCondition {
    fn from(v: RuleConditionSnapshot) -> Self {
        Self {
            cond_type: v.cond_type,
            match_mode: v.match_mode,
            values: v.values,
        }
    }
}

impl From<FfiRuleCondition> for RuleCondition {
    fn from(v: FfiRuleCondition) -> Self {
        Self {
            cond_type: v.cond_type,
            match_mode: v.match_mode,
            values: v.values,
        }
    }
}

impl From<RuleActionSnapshot> for FfiRuleAction {
    fn from(v: RuleActionSnapshot) -> Self {
        Self {
            action_type: v.action_type,
            value: v.value,
        }
    }
}

impl From<FfiRuleAction> for RuleAction {
    fn from(v: FfiRuleAction) -> Self {
        Self {
            action_type: v.action_type,
            value: v.value,
        }
    }
}

impl From<FfiRuleDraft> for RuleDraft {
    fn from(v: FfiRuleDraft) -> Self {
        Self {
            name: v.name,
            operator: v.operator,
            conditions: v.conditions.into_iter().map(Into::into).collect(),
            actions: v.actions.into_iter().map(Into::into).collect(),
            forwards: v.forwards,
            replies: v.replies,
            sends: v.sends,
        }
    }
}

impl From<RuleSnapshot> for FfiRule {
    fn from(v: RuleSnapshot) -> Self {
        Self {
            id: v.id,
            name: v.name,
            order: v.order,
            operator: v.operator,
            conditions: v.conditions.into_iter().map(Into::into).collect(),
            actions: v.actions.into_iter().map(Into::into).collect(),
            forwards: v.forwards,
            replies: v.replies,
            sends: v.sends,
            active: v.active,
            applied: v.applied,
            invalid_recipients: v.invalid_recipients,
        }
    }
}

impl From<FfiRuleDryRunInput> for RuleDryRunInput {
    fn from(v: FfiRuleDryRunInput) -> Self {
        Self {
            sender: v.sender,
            sender_name: v.sender_name,
            subject: v.subject,
            alias: v.alias,
            alias_description: v.alias_description,
            destination: v.destination,
            direction: v.direction,
            is_mailing_list: v.is_mailing_list,
            has_attachments: v.has_attachments,
            alias_is_wildcard: v.alias_is_wildcard,
        }
    }
}

impl From<RuleDryRunMatchSnapshot> for FfiRuleDryRunMatch {
    fn from(v: RuleDryRunMatchSnapshot) -> Self {
        Self {
            rule_id: v.rule_id,
            rule_name: v.rule_name,
            matched: v.matched,
            stopped_processing: v.stopped_processing,
            actions_summary: v.actions_summary,
        }
    }
}

impl From<AccessKeySnapshot> for FfiAccessKey {
    fn from(v: AccessKeySnapshot) -> Self {
        Self {
            id: v.id,
            name: v.name,
            created_at_iso: v.created_at_iso,
            expires_at_iso: v.expires_at_iso,
        }
    }
}

impl From<TotpSetupSnapshot> for FfiTotpSetup {
    fn from(v: TotpSetupSnapshot) -> Self {
        Self {
            secret: v.secret,
            account: v.account,
            uri: v.uri,
        }
    }
}

impl From<AppSnapshot> for FfiAppSnapshot {
    fn from(v: AppSnapshot) -> Self {
        Self {
            session_kind: v.session_kind.into(),
            auth_mode: v.auth_mode.into(),
            server_url: v.server_url,
            user_email: v.user_email,
            totp_enabled: v.totp_enabled,
            has_password: v.has_password,
            awaiting_email_verification: v.awaiting_email_verification,
            subscription: v.subscription.map(Into::into),
            active_tab: v.active_tab.into(),
            active_mail_section: v.active_mail_section.into(),
            is_busy: v.is_busy,
            is_refreshing: v.is_refreshing,
            search_query: v.search_query,
            active_filter: v.active_filter.into(),
            active_sort: v.active_sort.into(),
            total_aliases: v.total_aliases,
            active_count: v.active_count,
            paused_count: v.paused_count,
            pinned_count: v.pinned_count,
            trash_count: v.trash_count,
            visible_aliases: v.visible_aliases.into_iter().map(Into::into).collect(),
            widget_aliases: v.widget_aliases.into_iter().map(Into::into).collect(),
            selected_alias_id: v.selected_alias_id,
            selected_alias: v.selected_alias.map(Into::into),
            selected_bulk_ids: v.selected_bulk_ids,
            alias_contacts: v.alias_contacts.into_iter().map(Into::into).collect(),
            defaults: v.defaults.into(),
            wildcard_domain_info: v.wildcard_domain_info.map(Into::into),
            recipients: v.recipients.into_iter().map(Into::into).collect(),
            domains: v.domains.into_iter().map(Into::into).collect(),
            dns_config: v.dns_config.into(),
            last_dns_verify: v.last_dns_verify.map(Into::into),
            blocklist: v.blocklist.into_iter().map(Into::into).collect(),
            delivery_logs: v.delivery_logs.into_iter().map(Into::into).collect(),
            active_log_file: v.active_log_file.map(Into::into),
            account_settings: v.account_settings.into(),
            rules: v.rules.into_iter().map(Into::into).collect(),
            rule_dry_run_results: v.rule_dry_run_results.into_iter().map(Into::into).collect(),
            access_keys: v.access_keys.into_iter().map(Into::into).collect(),
            last_created_access_key: v.last_created_access_key,
            credentials: v.credentials.into_iter().map(Into::into).collect(),
            pending_totp_setup: v.pending_totp_setup.map(Into::into),
            last_totp_backup: v.last_totp_backup,
            pending_delete_account_otp: v.pending_delete_account_otp,
            announcements: v.announcements.into_iter().map(Into::into).collect(),
            unread_notices_count: v.unread_notices_count,
            last_exported_csv: v.last_exported_csv,
            last_import_result: v.last_import_result.map(Into::into),
            update_check: v.update_check.map(Into::into),
            stats: v.stats.into(),
            hygiene_audit: v.hygiene_audit.into(),
            ui_prefs: v.ui_prefs.into(),
            alert_prefs: v.alert_prefs.into(),
            last_created_alias_email: v.last_created_alias_email,
            error_banner: v.error_banner,
            snackbar: v.snackbar.map(Into::into),
        }
    }
}

impl From<PasskeyCredentialSnapshot> for FfiPasskeyCredential {
    fn from(v: PasskeyCredentialSnapshot) -> Self {
        Self {
            id: v.id,
            created_at_iso: v.created_at_iso,
        }
    }
}

impl From<WildcardDomainInfoSnapshot> for FfiWildcardDomainInfo {
    fn from(v: WildcardDomainInfoSnapshot) -> Self {
        Self {
            domain: v.domain,
            count: v.count,
            limit: v.limit,
            delimiters_used: v.delimiters_used,
        }
    }
}

impl From<AliasContactSnapshot> for FfiAliasContact {
    fn from(v: AliasContactSnapshot) -> Self {
        Self {
            id: v.id,
            alias_id: v.alias_id,
            target_email: v.target_email,
            display_name: v.display_name,
            reverse_address: v.reverse_address,
            last_used_iso: v.last_used_iso,
        }
    }
}

impl From<FfiCommand> for EngineCommand {
    fn from(v: FfiCommand) -> Self {
        match v {
            FfiCommand::Initialize => Self::Initialize,
            FfiCommand::SetAuthMode { mode } => Self::SetAuthMode(mode.into()),
            FfiCommand::CheckServerHealth { server_url } => Self::CheckServerHealth { server_url },
            FfiCommand::SignInEmail {
                server_url,
                email,
                password,
                remember,
            } => Self::SignInEmail {
                server_url,
                email,
                password: SecretString::new(password),
                remember,
            },
            FfiCommand::SubmitTotp { code } => Self::SubmitTotp { code },
            FfiCommand::CancelTotp => Self::CancelTotp,
            FfiCommand::SignInAccessKey {
                server_url,
                access_key,
            } => Self::SignInAccessKey {
                server_url,
                access_key: SecretString::new(access_key),
            },
            FfiCommand::InitiatePasswordReset { server_url, email } => {
                Self::InitiatePasswordReset { server_url, email }
            }
            FfiCommand::ConfirmPasswordReset {
                server_url,
                token,
                new_password,
            } => Self::ConfirmPasswordReset {
                server_url,
                token: SecretString::new(token),
                new_password: SecretString::new(new_password),
            },
            FfiCommand::RefreshAliases => Self::RefreshAliases,
            FfiCommand::RefreshAlias { alias_id } => Self::RefreshAlias { alias_id },
            FfiCommand::SetSearchQuery { query } => Self::SetSearchQuery(query),
            FfiCommand::SetAliasFilter { filter } => Self::SetAliasFilter(filter.into()),
            FfiCommand::SetAliasSort { sort } => Self::SetAliasSort(sort.into()),
            FfiCommand::OpenAliasDetail { alias_id } => Self::OpenAliasDetail { alias_id },
            FfiCommand::CloseAliasDetail => Self::CloseAliasDetail,
            FfiCommand::CreateAlias {
                domain,
                is_custom_domain,
                format,
                enabled,
                description,
                recipients,
                from_name,
                local_part,
                wildcard_local_part,
                wildcard_delimiter,
            } => Self::CreateAlias {
                domain,
                is_custom_domain,
                format: format.into(),
                enabled,
                description,
                recipients,
                from_name,
                local_part,
                wildcard_local_part,
                wildcard_delimiter: wildcard_delimiter.into(),
            },
            FfiCommand::ClearLastCreatedAlias => Self::ClearLastCreatedAlias,
            FfiCommand::EditAlias {
                alias_id,
                description,
                enabled,
                recipients,
                from_name,
            } => Self::EditAlias {
                alias_id,
                description,
                enabled,
                recipients,
                from_name,
            },
            FfiCommand::ToggleAliasEnabled { alias_id } => Self::ToggleAliasEnabled { alias_id },
            FfiCommand::ToggleAliasPinned { alias_id } => Self::ToggleAliasPinned { alias_id },
            FfiCommand::PauseAlias {
                alias_id,
                value,
                unit,
            } => Self::PauseAlias {
                alias_id,
                value,
                unit: unit.into(),
            },
            FfiCommand::UnpauseAlias { alias_id } => Self::UnpauseAlias { alias_id },
            FfiCommand::DeleteAlias { alias_id } => Self::DeleteAlias { alias_id },
            FfiCommand::RestoreAlias { alias_id } => Self::RestoreAlias { alias_id },
            FfiCommand::ForgetAliasPermanently { alias_id } => {
                Self::ForgetAliasPermanently { alias_id }
            }
            FfiCommand::ToggleBulkSelect { alias_id } => Self::ToggleBulkSelect { alias_id },
            FfiCommand::SelectAllVisibleBulk => Self::SelectAllVisibleBulk,
            FfiCommand::ClearBulkSelection => Self::ClearBulkSelection,
            FfiCommand::BulkEnable { enabled } => Self::BulkEnable { enabled },
            FfiCommand::BulkPin { pinned } => Self::BulkPin { pinned },
            FfiCommand::BulkDelete => Self::BulkDelete,
            FfiCommand::BulkRestore => Self::BulkRestore,
            FfiCommand::BulkForget => Self::BulkForget,
            FfiCommand::BulkPause { value, unit } => Self::BulkPause {
                value,
                unit: unit.into(),
            },
            FfiCommand::SetMailSection { section } => Self::SetMailSection(section.into()),
            FfiCommand::RefreshRecipients => Self::RefreshRecipients,
            FfiCommand::AddRecipient { email } => Self::AddRecipient { email },
            FfiCommand::SendRecipientOtp { recipient_id } => {
                Self::SendRecipientOtp { recipient_id }
            }
            FfiCommand::ActivateRecipient { recipient_id, otp } => {
                Self::ActivateRecipient { recipient_id, otp }
            }
            FfiCommand::UpdateRecipientPgp {
                recipient_id,
                pgp_key,
                pgp_enabled,
                pgp_inline,
            } => Self::UpdateRecipientPgp {
                recipient_id,
                pgp_key,
                pgp_enabled,
                pgp_inline,
            },
            FfiCommand::DeleteRecipient {
                recipient_id,
                replacement_recipients,
            } => Self::DeleteRecipient {
                recipient_id,
                replacement_recipients,
            },
            FfiCommand::RefreshDomains => Self::RefreshDomains,
            FfiCommand::AddDomain { name } => Self::AddDomain { name },
            FfiCommand::UpdateDomain {
                domain_id,
                description,
                recipient,
                from_name,
                enabled,
                catch_all,
                create_alias,
            } => Self::UpdateDomain {
                domain_id,
                description,
                recipient,
                from_name,
                enabled,
                catch_all,
                create_alias,
            },
            FfiCommand::VerifyDomainDns { domain_id } => Self::VerifyDomainDns { domain_id },
            FfiCommand::ClearLastDnsVerify => Self::ClearLastDnsVerify,
            FfiCommand::DeleteDomain { domain_id } => Self::DeleteDomain { domain_id },
            FfiCommand::RefreshBlocklist => Self::RefreshBlocklist,
            FfiCommand::AddBlocklistItem { item_type, value } => Self::AddBlocklistItem {
                item_type: item_type.into(),
                value,
            },
            FfiCommand::DeleteBlocklistItem { item_id } => Self::DeleteBlocklistItem { item_id },
            FfiCommand::RefreshDeliveryLogs => Self::RefreshDeliveryLogs,
            FfiCommand::ClearDeliveryLogs => Self::ClearDeliveryLogs,
            FfiCommand::FetchLogFile { log_id } => Self::FetchLogFile { log_id },
            FfiCommand::ClearLogFile => Self::ClearLogFile,
            FfiCommand::RefreshAccountSettings => Self::RefreshAccountSettings,
            FfiCommand::UpdateDefaultDomain { domain } => Self::UpdateDefaultDomain { domain },
            FfiCommand::UpdateDefaultRecipient { recipient } => {
                Self::UpdateDefaultRecipient { recipient }
            }
            FfiCommand::UpdateDefaultAliasFormat { format } => Self::UpdateDefaultAliasFormat {
                format: format.into(),
            },
            FfiCommand::UpdateDefaultFromName { from_name } => {
                Self::UpdateDefaultFromName { from_name }
            }
            FfiCommand::UpdateBlockTrackers { enabled } => Self::UpdateBlockTrackers { enabled },
            FfiCommand::UpdateRemoveHeader { enabled } => Self::UpdateRemoveHeader { enabled },
            FfiCommand::UpdateLogIssues { enabled } => Self::UpdateLogIssues { enabled },
            FfiCommand::UpdateListUnsubscribeBehaviour { behaviour } => {
                Self::UpdateListUnsubscribeBehaviour { behaviour }
            }
            FfiCommand::RefreshRules => Self::RefreshRules,
            FfiCommand::CreateRule { draft } => Self::CreateRule {
                draft: draft.into(),
            },
            FfiCommand::UpdateRule { rule_id, draft } => Self::UpdateRule {
                rule_id,
                draft: draft.into(),
            },
            FfiCommand::ToggleRuleActive { rule_id, active } => {
                Self::ToggleRuleActive { rule_id, active }
            }
            FfiCommand::MoveRule { rule_id, move_up } => Self::MoveRule { rule_id, move_up },
            FfiCommand::DeleteRule { rule_id } => Self::DeleteRule { rule_id },
            FfiCommand::RunRuleDryRun { input } => Self::RunRuleDryRun {
                input: input.into(),
            },
            FfiCommand::ClearRuleDryRun => Self::ClearRuleDryRun,
            FfiCommand::RefreshAccessKeys => Self::RefreshAccessKeys,
            FfiCommand::CreateAccessKey { name, expires_at } => {
                Self::CreateAccessKey { name, expires_at }
            }
            FfiCommand::ClearLastCreatedAccessKey => Self::ClearLastCreatedAccessKey,
            FfiCommand::DeleteAccessKey { key_id } => Self::DeleteAccessKey { key_id },
            FfiCommand::StartTotpEnable => Self::StartTotpEnable,
            FfiCommand::ConfirmTotpEnable { otp } => Self::ConfirmTotpEnable { otp },
            FfiCommand::CancelTotpEnable => Self::CancelTotpEnable,
            FfiCommand::ClearTotpBackup => Self::ClearTotpBackup,
            FfiCommand::DisableTotp { otp } => Self::DisableTotp { otp },
            FfiCommand::ChangePassword {
                old_password,
                new_password,
            } => Self::ChangePassword {
                old_password: SecretString::new(old_password),
                new_password: SecretString::new(new_password),
            },
            FfiCommand::ChangeAccountEmail {
                current_password,
                new_email,
            } => Self::ChangeAccountEmail {
                current_password: SecretString::new(current_password),
                new_email,
            },
            FfiCommand::SendAccountEmailOtp => Self::SendAccountEmailOtp,
            FfiCommand::VerifyAccountEmailOtp { otp } => Self::VerifyAccountEmailOtp { otp },
            FfiCommand::RefreshAnnouncements => Self::RefreshAnnouncements,
            FfiCommand::MarkNoticeRead { notice_id } => Self::MarkNoticeRead { notice_id },
            FfiCommand::MarkAllNoticesRead => Self::MarkAllNoticesRead,
            FfiCommand::ExportAliasesCsv => Self::ExportAliasesCsv,
            FfiCommand::ClearExportedCsv => Self::ClearExportedCsv,
            FfiCommand::ImportAliasesCsv { csv_bytes } => Self::ImportAliasesCsv { csv_bytes },
            FfiCommand::ClearImportResult => Self::ClearImportResult,
            FfiCommand::CheckAppUpdate {
                manifest_url,
                current_version,
            } => Self::CheckAppUpdate {
                manifest_url,
                current_version,
            },
            FfiCommand::ClearUpdateCheck => Self::ClearUpdateCheck,
            FfiCommand::FetchWildcardDomainInfo { domain } => {
                Self::FetchWildcardDomainInfo { domain }
            }
            FfiCommand::ClearWildcardDomainInfo => Self::ClearWildcardDomainInfo,
            FfiCommand::RefreshCredentials => Self::RefreshCredentials,
            FfiCommand::DeleteCredential { credential_id } => {
                Self::DeleteCredential { credential_id }
            }
            FfiCommand::RequestAccountDeletion { current_password } => {
                Self::RequestAccountDeletion {
                    current_password: current_password.map(SecretString::new),
                }
            }
            FfiCommand::CancelAccountDeletion => Self::CancelAccountDeletion,
            FfiCommand::ConfirmAccountDeletion { otp } => Self::ConfirmAccountDeletion { otp },
            FfiCommand::RefreshStats => Self::RefreshStats,
            FfiCommand::SaveAliasContact {
                alias_id,
                target_email,
                display_name,
            } => Self::SaveAliasContact {
                alias_id,
                target_email,
                display_name,
            },
            FfiCommand::DeleteAliasContact { contact_id } => {
                Self::DeleteAliasContact { contact_id }
            }
            FfiCommand::SetUiPreferences {
                theme_mode,
                theme_palette,
                app_icon,
                app_lock_enabled,
                screenshot_protection,
                reduced_motion,
                alias_card_style,
                show_recessed_copy_bar,
                show_card_telemetry_bar,
                snackbar_style,
                create_alias_style,
                privacy_mask_enabled,
                auto_clear_clipboard_enabled,
                auto_clear_clipboard_seconds,
            } => Self::SetUiPreferences {
                theme_mode: theme_mode.into(),
                theme_palette: theme_palette.into(),
                app_icon: app_icon.into(),
                app_lock_enabled,
                screenshot_protection,
                reduced_motion,
                alias_card_style: alias_card_style.into(),
                show_recessed_copy_bar,
                show_card_telemetry_bar,
                snackbar_style: snackbar_style.into(),
                create_alias_style: create_alias_style.into(),
                privacy_mask_enabled,
                auto_clear_clipboard_enabled,
                auto_clear_clipboard_seconds,
            },
            FfiCommand::SetAlertPreferences {
                enabled,
                interval_minutes,
                pinned_only,
                notify_forwards,
                notify_blocks,
                notify_bounces,
                notify_service_notices,
                spam_burst_only,
                hide_alias_in_notification,
                subscription_expiry_reminder,
            } => Self::SetAlertPreferences {
                enabled,
                interval_minutes,
                pinned_only,
                notify_forwards,
                notify_blocks,
                notify_bounces,
                notify_service_notices,
                spam_burst_only,
                hide_alias_in_notification,
                subscription_expiry_reminder,
            },
            FfiCommand::SetAliasLabel {
                alias_id,
                color_index,
                tags,
            } => Self::SetAliasLabel {
                alias_id,
                color_index,
                tags,
            },
            FfiCommand::SwitchTab { tab } => Self::SwitchTab(tab.into()),
            FfiCommand::SignOut => Self::SignOut,
            FfiCommand::DismissBanner => Self::DismissBanner,
            FfiCommand::DismissSnackbar => Self::DismissSnackbar,
        }
    }
}

#[cfg(test)]
mod tests {
    use nythe_domain::{
        NoticeBlockKind, Rule, RuleAction, RuleCondition, RuleDraft, RuleDryRunInput,
        evaluate_rules_dry_run, parse_announcement_notice, validate_rule_limits,
    };

    /// Runs specifically under `nythe-ffi`'s lean release dependency tree (`regex` without
    /// `unicode-*` tables) to guard against release-only regex failures.
    #[test]
    fn release_regex_parses_live_mailx_announcement_and_wrapper_divs() {
        let parsed = parse_announcement_notice(
            "New in Mailx: custom rules, blocklist, alias pausing and tracker blocking - 2026-11-11",
            "<div><p>Our recent update to Mailx is a major one. Details:</p><h3>Custom rules and blocklist</h3><p>You can now set up rules.</p><h3>Pause aliases</h3><p>Pause an alias for hours or days.</p><ul><li>Bullet item one</li></ul><p>Release notes: <a href=\"https://github.com/ivpn/mailx/releases/tag/1.15.0\">1.15.0</a></p></div>",
            "",
        );
        assert_eq!(
            parsed.title,
            "New in Mailx: custom rules, blocklist, alias pausing and tracker blocking"
        );
        assert_eq!(parsed.date_label, "Nov 11, 2026");
        assert_eq!(parsed.category, "Privacy & Security");
        let headings: Vec<&str> = parsed
            .blocks
            .iter()
            .filter(|b| b.kind == NoticeBlockKind::Heading)
            .map(|b| b.text.as_str())
            .collect();
        assert_eq!(
            headings,
            vec!["Custom rules and blocklist", "Pause aliases"]
        );
        assert!(
            parsed
                .blocks
                .iter()
                .any(|b| b.kind == NoticeBlockKind::Bullet && b.text == "Bullet item one")
        );
        assert!(parsed.blocks.iter().any(|b| b.kind == NoticeBlockKind::Link
            && b.url == "https://github.com/ivpn/mailx/releases/tag/1.15.0"));
    }

    #[test]
    fn release_regex_supports_ascii_shorthands_in_automation_rules() {
        let draft = RuleDraft {
            name: "Invoice match".into(),
            operator: "AND".into(),
            forwards: true,
            replies: false,
            sends: false,
            conditions: vec![RuleCondition {
                cond_type: "subject".into(),
                match_mode: "regex".into(),
                values: vec![r"(?i)invoice\s+#\d+".into()],
            }],
            actions: vec![RuleAction {
                action_type: "hide_banner".into(),
                value: String::new(),
            }],
        };
        validate_rule_limits(&draft, 0).expect("regex draft must validate without unicode tables");

        let rule = Rule {
            id: "r1".into(),
            name: draft.name,
            order: 0,
            operator: "AND".into(),
            conditions: draft.conditions,
            actions: draft.actions,
            forwards: true,
            replies: false,
            sends: false,
            active: true,
            applied: 0,
            last_applied_at: None,
            invalid_recipients: false,
        };
        let dry = evaluate_rules_dry_run(
            &[rule],
            &RuleDryRunInput {
                sender: "billing@example.org".into(),
                sender_name: "Billing".into(),
                subject: "INVOICE  #4821".into(),
                alias: "example@mailx.net".into(),
                alias_description: String::new(),
                destination: String::new(),
                direction: "forward".into(),
                is_mailing_list: false,
                has_attachments: false,
                alias_is_wildcard: false,
            },
        );
        assert_eq!(dry.len(), 1);
        assert!(dry[0].matched);
        assert_eq!(dry[0].rule_id, "r1");
    }
}
