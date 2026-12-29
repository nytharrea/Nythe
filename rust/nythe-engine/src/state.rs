use nythe_domain::{
    AliasCardStyle, AliasFilter, AliasFormat, AliasSort, AppIconChoice, BlocklistType,
    CreateAliasStyle, DomainHealth, HygieneIssueKind, NoticeBlockKind, SnackbarStyle,
    SubscriptionUrgency, ThemeMode, ThemePalette,
};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AppTab {
    Stats,
    Mail,
    Aliases,
    Rules,
    Settings,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum MailSection {
    Recipients,
    Domains,
    Blocklist,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SessionKindUi {
    SignedOut,
    FullWeb,
    AccessKeyApi,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AuthUiMode {
    EmailPassword,
    AccessKey,
    TotpChallenge,
    PasswordReset,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AliasRowSnapshot {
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

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CustomDomainOptionSnapshot {
    pub id: String,
    pub name: String,
    pub enabled: bool,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct DefaultsSnapshot {
    pub default_domain: String,
    pub built_in_domains: Vec<String>,
    pub custom_domains: Vec<CustomDomainOptionSnapshot>,
    pub default_recipient: String,
    pub verified_recipients: Vec<String>,
    pub default_alias_format: AliasFormat,
    pub default_from_name: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RecipientSnapshot {
    pub id: String,
    pub email: String,
    pub is_active: bool,
    pub has_pgp_key: bool,
    pub pgp_key_hash: String,
    pub pgp_enabled: bool,
    pub pgp_inline: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CustomDomainSnapshot {
    pub id: String,
    pub name: String,
    pub description: String,
    pub recipient: String,
    pub from_name: String,
    pub enabled: bool,
    pub catch_all: bool,
    pub create_alias: bool,
    pub health: DomainHealth,
    pub owner_verified: bool,
    pub mx_verified: bool,
    pub send_verified: bool,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct DnsConfigSnapshot {
    pub verify: String,
    pub domain: String,
    pub dkim_selectors: Vec<String>,
    pub mx_hosts: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DnsRecordCheckSnapshot {
    pub name: String,
    pub passed: bool,
    pub error: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DnsVerifyResultSnapshot {
    pub domain_id: String,
    pub all_passed: bool,
    pub message: String,
    pub checks: Vec<DnsRecordCheckSnapshot>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct BlocklistItemSnapshot {
    pub id: String,
    pub item_type: BlocklistType,
    pub value: String,
    pub blocked: i64,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DeliveryLogSnapshot {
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

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct AccountSettingsSnapshot {
    pub has_loaded: bool,
    pub domain: String,
    pub recipient: String,
    pub from_name: String,
    pub alias_format: AliasFormat,
    pub log_issues: bool,
    pub remove_header: bool,
    pub list_unsubscribe_behaviour: i32,
    pub block_trackers: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RuleConditionSnapshot {
    pub cond_type: String,
    pub match_mode: String,
    pub values: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RuleActionSnapshot {
    pub action_type: String,
    pub value: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RuleSnapshot {
    pub id: String,
    pub name: String,
    pub order: i32,
    pub operator: String,
    pub conditions: Vec<RuleConditionSnapshot>,
    pub actions: Vec<RuleActionSnapshot>,
    pub forwards: bool,
    pub replies: bool,
    pub sends: bool,
    pub active: bool,
    pub applied: i64,
    pub invalid_recipients: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RuleDryRunMatchSnapshot {
    pub rule_id: String,
    pub rule_name: String,
    pub matched: bool,
    pub stopped_processing: bool,
    pub actions_summary: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AccessKeySnapshot {
    pub id: String,
    pub name: String,
    pub created_at_iso: String,
    pub expires_at_iso: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TotpSetupSnapshot {
    pub secret: String,
    pub account: String,
    pub uri: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DailyStatBucketSnapshot {
    pub day_label: String,
    pub date_iso: String,
    pub forwards: i64,
    pub blocks: i64,
    pub replies: i64,
    pub sends: i64,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DomainTrafficSnapshot {
    pub domain: String,
    pub alias_count: u32,
    pub forwards: i64,
    pub blocks: i64,
    pub total: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct StatsSnapshot {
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
    pub daily_7d: Vec<DailyStatBucketSnapshot>,
    pub domain_breakdown: Vec<DomainTrafficSnapshot>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct HygieneIssueSnapshot {
    pub kind: HygieneIssueKind,
    pub target_id: String,
    pub title: String,
    pub detail: String,
    pub count: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct HygieneAuditSnapshot {
    pub total_issues: u32,
    pub spam_magnets: Vec<HygieneIssueSnapshot>,
    pub dormant_aliases: Vec<HygieneIssueSnapshot>,
    pub domain_issues: Vec<HygieneIssueSnapshot>,
    pub recipients_without_pgp: Vec<HygieneIssueSnapshot>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct NoticeBlockSnapshot {
    pub kind: NoticeBlockKind,
    pub text: String,
    pub url: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AnnouncementSnapshot {
    pub id: String,
    pub title: String,
    pub date_label: String,
    pub category: String,
    pub excerpt: String,
    pub body: String,
    pub blocks: Vec<NoticeBlockSnapshot>,
    pub link: String,
    pub is_read: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AliasImportSkipSnapshot {
    pub row: u32,
    pub alias: String,
    pub reason: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AliasImportResultSnapshot {
    pub message: String,
    pub count: u32,
    pub skipped: Vec<AliasImportSkipSnapshot>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LogFileSnapshot {
    pub log_id: String,
    pub content: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct UpdateCheckSnapshot {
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

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PasskeyCredentialSnapshot {
    pub id: String,
    pub created_at_iso: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct WildcardDomainInfoSnapshot {
    pub domain: String,
    pub count: u32,
    pub limit: u32,
    pub delimiters_used: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AliasContactSnapshot {
    pub id: String,
    pub alias_id: String,
    pub target_email: String,
    pub display_name: String,
    pub reverse_address: String,
    pub last_used_iso: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct UiPrefsSnapshot {
    pub theme_mode: ThemeMode,
    pub theme_palette: ThemePalette,
    pub app_icon: AppIconChoice,
    pub app_lock_enabled: bool,
    pub screenshot_protection: bool,
    pub reduced_motion: bool,
    pub alias_card_style: AliasCardStyle,
    pub show_recessed_copy_bar: bool,
    pub show_card_telemetry_bar: bool,
    pub snackbar_style: SnackbarStyle,
    pub create_alias_style: CreateAliasStyle,
    pub privacy_mask_enabled: bool,
    pub auto_clear_clipboard_enabled: bool,
    pub auto_clear_clipboard_seconds: u32,
}

impl Default for UiPrefsSnapshot {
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

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct AlertPrefsSnapshot {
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

impl Default for AlertPrefsSnapshot {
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

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SubscriptionSnapshot {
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
    pub urgency: SubscriptionUrgency,
    pub should_warn_14d: bool,
    pub should_warn_3d: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SnackbarSnapshot {
    pub id: u64,
    pub message: String,
    pub is_error: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AppSnapshot {
    pub session_kind: SessionKindUi,
    pub auth_mode: AuthUiMode,
    pub server_url: String,
    pub user_email: String,
    pub totp_enabled: bool,
    pub has_password: bool,
    pub awaiting_email_verification: bool,
    pub subscription: Option<SubscriptionSnapshot>,
    pub active_tab: AppTab,
    pub active_mail_section: MailSection,
    pub is_busy: bool,
    pub is_refreshing: bool,
    pub search_query: String,
    pub active_filter: AliasFilter,
    pub active_sort: AliasSort,
    pub total_aliases: u32,
    pub active_count: u32,
    pub paused_count: u32,
    pub pinned_count: u32,
    pub trash_count: u32,
    pub visible_aliases: Vec<AliasRowSnapshot>,
    pub widget_aliases: Vec<AliasRowSnapshot>,
    pub selected_alias_id: Option<String>,
    pub selected_alias: Option<AliasRowSnapshot>,
    pub selected_bulk_ids: Vec<String>,
    pub alias_contacts: Vec<AliasContactSnapshot>,
    pub defaults: DefaultsSnapshot,
    pub wildcard_domain_info: Option<WildcardDomainInfoSnapshot>,
    pub recipients: Vec<RecipientSnapshot>,
    pub domains: Vec<CustomDomainSnapshot>,
    pub dns_config: DnsConfigSnapshot,
    pub last_dns_verify: Option<DnsVerifyResultSnapshot>,
    pub blocklist: Vec<BlocklistItemSnapshot>,
    pub delivery_logs: Vec<DeliveryLogSnapshot>,
    pub active_log_file: Option<LogFileSnapshot>,
    pub account_settings: AccountSettingsSnapshot,
    pub rules: Vec<RuleSnapshot>,
    pub rule_dry_run_results: Vec<RuleDryRunMatchSnapshot>,
    pub access_keys: Vec<AccessKeySnapshot>,
    pub last_created_access_key: Option<String>,
    pub credentials: Vec<PasskeyCredentialSnapshot>,
    pub pending_totp_setup: Option<TotpSetupSnapshot>,
    pub last_totp_backup: Option<String>,
    pub pending_delete_account_otp: Option<String>,
    pub announcements: Vec<AnnouncementSnapshot>,
    pub unread_notices_count: u32,
    pub last_exported_csv: Option<String>,
    pub last_import_result: Option<AliasImportResultSnapshot>,
    pub update_check: Option<UpdateCheckSnapshot>,
    pub stats: StatsSnapshot,
    pub hygiene_audit: HygieneAuditSnapshot,
    pub ui_prefs: UiPrefsSnapshot,
    pub alert_prefs: AlertPrefsSnapshot,
    pub last_created_alias_email: Option<String>,
    pub error_banner: Option<String>,
    pub snackbar: Option<SnackbarSnapshot>,
}

impl Default for AppSnapshot {
    fn default() -> Self {
        Self {
            session_kind: SessionKindUi::SignedOut,
            auth_mode: AuthUiMode::EmailPassword,
            server_url: nythe_domain::DEFAULT_MAILX_API_URL.to_string(),
            user_email: String::new(),
            totp_enabled: false,
            has_password: true,
            awaiting_email_verification: false,
            subscription: None,
            active_tab: AppTab::Aliases,
            active_mail_section: MailSection::Recipients,
            is_busy: false,
            is_refreshing: false,
            search_query: String::new(),
            active_filter: AliasFilter::All,
            active_sort: AliasSort::Newest,
            total_aliases: 0,
            active_count: 0,
            paused_count: 0,
            pinned_count: 0,
            trash_count: 0,
            visible_aliases: Vec::new(),
            widget_aliases: Vec::new(),
            selected_alias_id: None,
            selected_alias: None,
            selected_bulk_ids: Vec::new(),
            alias_contacts: Vec::new(),
            defaults: DefaultsSnapshot::default(),
            wildcard_domain_info: None,
            recipients: Vec::new(),
            domains: Vec::new(),
            dns_config: DnsConfigSnapshot::default(),
            last_dns_verify: None,
            blocklist: Vec::new(),
            delivery_logs: Vec::new(),
            active_log_file: None,
            account_settings: AccountSettingsSnapshot::default(),
            rules: Vec::new(),
            rule_dry_run_results: Vec::new(),
            access_keys: Vec::new(),
            last_created_access_key: None,
            credentials: Vec::new(),
            pending_totp_setup: None,
            last_totp_backup: None,
            pending_delete_account_otp: None,
            announcements: Vec::new(),
            unread_notices_count: 0,
            last_exported_csv: None,
            last_import_result: None,
            update_check: None,
            stats: StatsSnapshot::default(),
            hygiene_audit: HygieneAuditSnapshot::default(),
            ui_prefs: UiPrefsSnapshot::default(),
            alert_prefs: AlertPrefsSnapshot::default(),
            last_created_alias_email: None,
            error_banner: None,
            snackbar: None,
        }
    }
}
