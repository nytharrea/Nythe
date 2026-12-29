mod aliases;
mod auth;
mod mail_hub;
mod rules;
mod security;
mod sync;
mod updates;

use std::collections::{BTreeMap, BTreeSet};
use std::path::Path;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, RwLock};

use chrono::{DateTime, Datelike, Duration, Utc};
#[cfg(feature = "self-updater")]
use nythe_domain::is_newer_semver;
use nythe_domain::{
    AccessKey, AccountSettings, ActivityPollOutcome, AlertPreferences, Alias, AliasCardStyle,
    AliasContact, AliasFilter, AliasFormat, AliasLabel, AliasPauseReq, AliasSort, AppIconChoice,
    BlocklistItem, BlocklistType, CreateAliasDraft, CreateAliasStyle, CustomDomain,
    DEFAULT_MAILX_API_URL, DefaultsResponse, DeliveryLog, DnsConfig, ListUnsubscribeBehaviour,
    MessageType, ParsedNotice, PauseUnit, Recipient, Rule, RuleDraft, RuleDryRunInput,
    SecretString, SnackbarStyle, Subscription, ThemeMode, ThemePalette, UiPreferences, UserStats,
    WildcardDelimiter, build_activity_baseline, build_send_from_alias_address,
    compute_alias_activity_delta, diagnose_smtp_bounce, evaluate_rules_dry_run,
    filter_aliases_locally_with_labels, mask_alias_email, normalize_and_validate_blocklist_entry,
    run_offline_hygiene_audit, sanitize_alias_label, summarize_subscription, validate_access_key,
    validate_activation_otp, validate_create_alias_draft, validate_email_basic, validate_fqdn,
    validate_from_name, validate_https_server_url, validate_new_password, validate_password,
    validate_pause_request, validate_pgp_public_key_armor, validate_reset_token,
    validate_rule_limits, validate_totp,
};
#[cfg(feature = "self-updater")]
use nythe_net::fetch_update_manifest;
use nythe_net::{
    AuthSession, LoginOutcome, MailxApiError, MailxClient, SessionScope, SingleFlightGuard,
};
use nythe_storage::vault::PersistedSessionKind;
use nythe_storage::{PersistedSession, VaultStore};
use tokio::sync::Semaphore;
use tokio::task::JoinSet;

use crate::state::{
    AccessKeySnapshot, AccountSettingsSnapshot, AlertPrefsSnapshot, AliasContactSnapshot,
    AliasImportResultSnapshot, AliasImportSkipSnapshot, AliasRowSnapshot, AnnouncementSnapshot,
    AppSnapshot, AppTab, AuthUiMode, BlocklistItemSnapshot, CustomDomainOptionSnapshot,
    CustomDomainSnapshot, DailyStatBucketSnapshot, DefaultsSnapshot, DeliveryLogSnapshot,
    DnsConfigSnapshot, DnsRecordCheckSnapshot, DnsVerifyResultSnapshot, DomainTrafficSnapshot,
    HygieneAuditSnapshot, HygieneIssueSnapshot, LogFileSnapshot, MailSection, NoticeBlockSnapshot,
    PasskeyCredentialSnapshot, RecipientSnapshot, RuleActionSnapshot, RuleConditionSnapshot,
    RuleDryRunMatchSnapshot, RuleSnapshot, SessionKindUi, SnackbarSnapshot, StatsSnapshot,
    SubscriptionSnapshot, TotpSetupSnapshot, UiPrefsSnapshot, UpdateCheckSnapshot,
    WildcardDomainInfoSnapshot,
};

const BULK_PAUSE_MAX_CONCURRENCY: usize = 3;

pub trait EngineObserver: Send + Sync {
    fn on_state_changed(&self, snapshot: AppSnapshot);
}

#[derive(Debug, Clone)]
pub enum EngineCommand {
    Initialize,
    SetAuthMode(AuthUiMode),
    CheckServerHealth {
        server_url: String,
    },
    SignInEmail {
        server_url: String,
        email: String,
        password: SecretString,
        remember: bool,
    },
    SubmitTotp {
        code: String,
    },
    CancelTotp,
    SignInAccessKey {
        server_url: String,
        access_key: SecretString,
    },
    InitiatePasswordReset {
        server_url: String,
        email: String,
    },
    ConfirmPasswordReset {
        server_url: String,
        token: SecretString,
        new_password: SecretString,
    },
    RefreshAliases,
    RefreshAlias {
        alias_id: String,
    },
    SetSearchQuery(String),
    SetAliasFilter(AliasFilter),
    SetAliasSort(AliasSort),
    OpenAliasDetail {
        alias_id: String,
    },
    CloseAliasDetail,
    CreateAlias {
        domain: String,
        is_custom_domain: bool,
        format: AliasFormat,
        enabled: bool,
        description: String,
        recipients: String,
        from_name: String,
        local_part: String,
        wildcard_local_part: String,
        wildcard_delimiter: WildcardDelimiter,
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
        unit: PauseUnit,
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
        unit: PauseUnit,
    },
    SetMailSection(MailSection),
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
        item_type: BlocklistType,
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
        format: AliasFormat,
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
        draft: RuleDraft,
    },
    UpdateRule {
        rule_id: String,
        draft: RuleDraft,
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
        input: RuleDryRunInput,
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
        old_password: SecretString,
        new_password: SecretString,
    },
    ChangeAccountEmail {
        current_password: SecretString,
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
        current_password: Option<SecretString>,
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
        theme_mode: ThemeMode,
        theme_palette: ThemePalette,
        app_icon: AppIconChoice,
        app_lock_enabled: bool,
        screenshot_protection: bool,
        reduced_motion: bool,
        alias_card_style: AliasCardStyle,
        show_recessed_copy_bar: bool,
        show_card_telemetry_bar: bool,
        snackbar_style: SnackbarStyle,
        create_alias_style: CreateAliasStyle,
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
    SwitchTab(AppTab),
    SignOut,
    DismissBanner,
    DismissSnackbar,
}

struct PendingTotp {
    server_url: String,
    email: String,
    password: SecretString,
    remember: bool,
}

struct CoreData {
    snapshot: AppSnapshot,
    all_aliases: Vec<Alias>,
    all_alias_contacts: Vec<AliasContact>,
    all_alias_labels: BTreeMap<String, AliasLabel>,
    all_recipients: Vec<Recipient>,
    all_domains: Vec<CustomDomain>,
    all_blocklist: Vec<BlocklistItem>,
    all_logs: Vec<DeliveryLog>,
    all_rules: Vec<Rule>,
    all_access_keys: Vec<AccessKey>,
    all_notices: Vec<ParsedNotice>,
    read_notice_ids: BTreeSet<String>,
    recipients_loaded: bool,
    domains_loaded: bool,
    blocklist_loaded: bool,
    rules_loaded: bool,
    logs_loaded: bool,
    server_stats: Option<UserStats>,
    client: Option<Arc<MailxClient>>,
    pending_totp: Option<PendingTotp>,
}

pub struct NytheEngine {
    vault: Arc<VaultStore>,
    core: RwLock<CoreData>,
    observers: RwLock<Vec<Arc<dyn EngineObserver>>>,
    single_flight: SingleFlightGuard,
    snack_seq: AtomicU64,
}

impl NytheEngine {
    pub fn open(db_path: impl AsRef<Path>, dek_bytes: &[u8]) -> Result<Self, String> {
        let vault = Arc::new(VaultStore::open(db_path, dek_bytes).map_err(|e| e.to_string())?);
        let prefs = vault.load_ui_prefs().unwrap_or_default().sanitized();
        let alert_prefs = vault.load_alert_prefs().unwrap_or_default().sanitized();
        let cached_contacts = vault.load_alias_contacts().unwrap_or_default();
        let cached_labels = vault.load_alias_labels().unwrap_or_default();
        let cached_read_notices: BTreeSet<String> = vault
            .load_read_notice_ids()
            .unwrap_or_default()
            .into_iter()
            .collect();
        let snapshot = AppSnapshot {
            ui_prefs: prefs_to_snapshot(prefs),
            alert_prefs: alert_prefs_to_snapshot(alert_prefs),
            ..AppSnapshot::default()
        };
        Ok(Self {
            vault,
            core: RwLock::new(CoreData {
                snapshot,
                all_aliases: Vec::new(),
                all_alias_contacts: cached_contacts,
                all_alias_labels: cached_labels,
                all_recipients: Vec::new(),
                all_domains: Vec::new(),
                all_blocklist: Vec::new(),
                all_logs: Vec::new(),
                all_rules: Vec::new(),
                all_access_keys: Vec::new(),
                all_notices: Vec::new(),
                read_notice_ids: cached_read_notices,
                recipients_loaded: false,
                domains_loaded: false,
                blocklist_loaded: false,
                rules_loaded: false,
                logs_loaded: false,
                server_stats: None,
                client: None,
                pending_totp: None,
            }),
            observers: RwLock::new(Vec::new()),
            single_flight: SingleFlightGuard::new(),
            snack_seq: AtomicU64::new(1),
        })
    }

    pub fn rotate_dek(&self, new_dek_bytes: &[u8]) -> Result<(), String> {
        self.vault
            .rotate_dek(new_dek_bytes)
            .map_err(|e| e.to_string())
    }

    pub fn current_state(&self) -> AppSnapshot {
        self.core
            .read()
            .map(|c| c.snapshot.clone())
            .unwrap_or_default()
    }

    pub fn subscribe(&self, observer: Arc<dyn EngineObserver>) {
        if let Ok(mut list) = self.observers.write() {
            list.push(Arc::clone(&observer));
        }
        observer.on_state_changed(self.current_state());
    }

    pub async fn dispatch(&self, cmd: EngineCommand) {
        match cmd {
            EngineCommand::Initialize => self.handle_initialize().await,
            EngineCommand::SetAuthMode(mode) => self.mutate_and_notify(|c| {
                c.snapshot.auth_mode = mode;
                c.snapshot.error_banner = None;
            }),
            EngineCommand::CheckServerHealth { server_url } => {
                self.handle_check_health(&server_url).await
            }
            EngineCommand::SignInEmail {
                server_url,
                email,
                password,
                remember,
            } => {
                self.handle_sign_in_email(&server_url, &email, password, remember)
                    .await
            }
            EngineCommand::SubmitTotp { code } => self.handle_submit_totp(&code).await,
            EngineCommand::CancelTotp => self.mutate_and_notify(|c| {
                c.pending_totp = None;
                c.snapshot.auth_mode = AuthUiMode::EmailPassword;
                c.snapshot.error_banner = None;
            }),
            EngineCommand::SignInAccessKey {
                server_url,
                access_key,
            } => {
                self.handle_sign_in_access_key(&server_url, access_key)
                    .await
            }
            EngineCommand::InitiatePasswordReset { server_url, email } => {
                self.handle_initiate_reset(&server_url, &email).await
            }
            EngineCommand::ConfirmPasswordReset {
                server_url,
                token,
                new_password,
            } => {
                self.handle_confirm_reset(&server_url, token, new_password)
                    .await
            }
            EngineCommand::RefreshAliases => self.handle_refresh_aliases().await,
            EngineCommand::RefreshAlias { alias_id } => self.handle_refresh_alias(&alias_id).await,
            EngineCommand::SetSearchQuery(q) => self.mutate_and_notify(|c| {
                c.snapshot.search_query = q;
                recompute_visible_aliases(c);
            }),
            EngineCommand::SetAliasFilter(f) => self.mutate_and_notify(|c| {
                c.snapshot.active_filter = f;
                c.snapshot.selected_bulk_ids.clear();
                recompute_visible_aliases(c);
            }),
            EngineCommand::SetAliasSort(s) => self.mutate_and_notify(|c| {
                c.snapshot.active_sort = s;
                recompute_visible_aliases(c);
            }),
            EngineCommand::OpenAliasDetail { alias_id } => {
                let is_full = self
                    .core
                    .read()
                    .map(|c| c.snapshot.session_kind == SessionKindUi::FullWeb)
                    .unwrap_or(false);
                let should_fetch_logs = self
                    .core
                    .read()
                    .map(|c| c.snapshot.session_kind == SessionKindUi::FullWeb && !c.logs_loaded)
                    .unwrap_or(false);
                self.mutate_and_notify(|c| {
                    c.snapshot.selected_alias_id = Some(alias_id.clone());
                    recompute_selected_alias(c);
                });
                if is_full {
                    self.handle_refresh_alias(&alias_id).await;
                }
                if should_fetch_logs {
                    self.handle_refresh_delivery_logs(true).await;
                }
            }
            EngineCommand::CloseAliasDetail => self.mutate_and_notify(|c| {
                c.snapshot.selected_alias_id = None;
                c.snapshot.selected_alias = None;
            }),
            EngineCommand::CreateAlias {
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
            } => {
                self.handle_create_alias(CreateAliasDraft {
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
                })
                .await
            }
            EngineCommand::ClearLastCreatedAlias => self.mutate_and_notify(|c| {
                c.snapshot.last_created_alias_email = None;
            }),
            EngineCommand::EditAlias {
                alias_id,
                description,
                enabled,
                recipients,
                from_name,
            } => {
                self.handle_edit_alias(&alias_id, &description, enabled, &recipients, &from_name)
                    .await
            }
            EngineCommand::ToggleAliasEnabled { alias_id } => {
                self.handle_toggle_enabled(&alias_id).await
            }
            EngineCommand::ToggleAliasPinned { alias_id } => {
                self.handle_toggle_pinned(&alias_id).await
            }
            EngineCommand::PauseAlias {
                alias_id,
                value,
                unit,
            } => self.handle_pause_alias(&alias_id, value, unit).await,
            EngineCommand::UnpauseAlias { alias_id } => self.handle_unpause_alias(&alias_id).await,
            EngineCommand::DeleteAlias { alias_id } => self.handle_delete_alias(&alias_id).await,
            EngineCommand::RestoreAlias { alias_id } => self.handle_restore_alias(&alias_id).await,
            EngineCommand::ForgetAliasPermanently { alias_id } => {
                self.handle_forget_alias(&alias_id).await
            }
            EngineCommand::ToggleBulkSelect { alias_id } => self.mutate_and_notify(|c| {
                if let Some(pos) = c
                    .snapshot
                    .selected_bulk_ids
                    .iter()
                    .position(|id| id == &alias_id)
                {
                    c.snapshot.selected_bulk_ids.remove(pos);
                } else {
                    c.snapshot.selected_bulk_ids.push(alias_id);
                }
            }),
            EngineCommand::SelectAllVisibleBulk => self.mutate_and_notify(|c| {
                c.snapshot.selected_bulk_ids = c
                    .snapshot
                    .visible_aliases
                    .iter()
                    .map(|a| a.id.clone())
                    .collect();
            }),
            EngineCommand::ClearBulkSelection => self.mutate_and_notify(|c| {
                c.snapshot.selected_bulk_ids.clear();
            }),
            EngineCommand::BulkEnable { enabled } => self.handle_bulk_enable(enabled).await,
            EngineCommand::BulkPin { pinned } => self.handle_bulk_pin(pinned).await,
            EngineCommand::BulkDelete => self.handle_bulk_delete().await,
            EngineCommand::BulkRestore => self.handle_bulk_restore().await,
            EngineCommand::BulkForget => self.handle_bulk_forget().await,
            EngineCommand::BulkPause { value, unit } => self.handle_bulk_pause(value, unit).await,
            EngineCommand::SetMailSection(section) => self.handle_set_mail_section(section).await,
            EngineCommand::RefreshRecipients => self.handle_refresh_recipients().await,
            EngineCommand::AddRecipient { email } => self.handle_add_recipient(&email).await,
            EngineCommand::SendRecipientOtp { recipient_id } => {
                self.handle_send_recipient_otp(&recipient_id).await
            }
            EngineCommand::ActivateRecipient { recipient_id, otp } => {
                self.handle_activate_recipient(&recipient_id, &otp).await
            }
            EngineCommand::UpdateRecipientPgp {
                recipient_id,
                pgp_key,
                pgp_enabled,
                pgp_inline,
            } => {
                self.handle_update_recipient_pgp(&recipient_id, &pgp_key, pgp_enabled, pgp_inline)
                    .await
            }
            EngineCommand::DeleteRecipient {
                recipient_id,
                replacement_recipients,
            } => {
                self.handle_delete_recipient(&recipient_id, &replacement_recipients)
                    .await
            }
            EngineCommand::RefreshDomains => self.handle_refresh_domains().await,
            EngineCommand::AddDomain { name } => self.handle_add_domain(&name).await,
            EngineCommand::UpdateDomain {
                domain_id,
                description,
                recipient,
                from_name,
                enabled,
                catch_all,
                create_alias,
            } => {
                self.handle_update_domain(
                    &domain_id,
                    &description,
                    &recipient,
                    &from_name,
                    enabled,
                    catch_all,
                    create_alias,
                )
                .await
            }
            EngineCommand::VerifyDomainDns { domain_id } => {
                self.handle_verify_domain_dns(&domain_id).await
            }
            EngineCommand::ClearLastDnsVerify => self.mutate_and_notify(|c| {
                c.snapshot.last_dns_verify = None;
            }),
            EngineCommand::DeleteDomain { domain_id } => {
                self.handle_delete_domain(&domain_id).await
            }
            EngineCommand::RefreshBlocklist => self.handle_refresh_blocklist().await,
            EngineCommand::AddBlocklistItem { item_type, value } => {
                self.handle_add_blocklist_item(item_type, &value).await
            }
            EngineCommand::DeleteBlocklistItem { item_id } => {
                self.handle_delete_blocklist_item(&item_id).await
            }
            EngineCommand::RefreshDeliveryLogs => self.handle_refresh_delivery_logs(false).await,
            EngineCommand::ClearDeliveryLogs => self.handle_clear_delivery_logs().await,
            EngineCommand::FetchLogFile { log_id } => self.handle_fetch_log_file(&log_id).await,
            EngineCommand::ClearLogFile => self.mutate_and_notify(|c| {
                c.snapshot.active_log_file = None;
            }),
            EngineCommand::RefreshAccountSettings => self.handle_refresh_account_settings().await,
            EngineCommand::UpdateDefaultDomain { domain } => {
                self.handle_update_default_domain(&domain).await
            }
            EngineCommand::UpdateDefaultRecipient { recipient } => {
                self.handle_update_default_recipient(&recipient).await
            }
            EngineCommand::UpdateDefaultAliasFormat { format } => {
                self.handle_update_default_alias_format(format).await
            }
            EngineCommand::UpdateDefaultFromName { from_name } => {
                self.handle_update_default_from_name(&from_name).await
            }
            EngineCommand::UpdateBlockTrackers { enabled } => {
                self.handle_update_block_trackers(enabled).await
            }
            EngineCommand::UpdateRemoveHeader { enabled } => {
                self.handle_update_remove_header(enabled).await
            }
            EngineCommand::UpdateLogIssues { enabled } => {
                self.handle_update_log_issues(enabled).await
            }
            EngineCommand::UpdateListUnsubscribeBehaviour { behaviour } => {
                self.handle_update_list_unsubscribe_behaviour(behaviour)
                    .await
            }
            EngineCommand::RefreshRules => self.handle_refresh_rules().await,
            EngineCommand::CreateRule { draft } => self.handle_create_rule(draft).await,
            EngineCommand::UpdateRule { rule_id, draft } => {
                self.handle_update_rule(&rule_id, draft).await
            }
            EngineCommand::ToggleRuleActive { rule_id, active } => {
                self.handle_toggle_rule_active(&rule_id, active).await
            }
            EngineCommand::MoveRule { rule_id, move_up } => {
                self.handle_move_rule(&rule_id, move_up).await
            }
            EngineCommand::DeleteRule { rule_id } => self.handle_delete_rule(&rule_id).await,
            EngineCommand::RunRuleDryRun { input } => self.handle_run_rule_dry_run(&input),
            EngineCommand::ClearRuleDryRun => self.mutate_and_notify(|c| {
                c.snapshot.rule_dry_run_results.clear();
            }),
            EngineCommand::RefreshAccessKeys => self.handle_refresh_access_keys().await,
            EngineCommand::CreateAccessKey { name, expires_at } => {
                self.handle_create_access_key(&name, &expires_at).await
            }
            EngineCommand::ClearLastCreatedAccessKey => self.mutate_and_notify(|c| {
                c.snapshot.last_created_access_key = None;
            }),
            EngineCommand::DeleteAccessKey { key_id } => {
                self.handle_delete_access_key(&key_id).await
            }
            EngineCommand::StartTotpEnable => self.handle_start_totp_enable().await,
            EngineCommand::ConfirmTotpEnable { otp } => self.handle_confirm_totp_enable(&otp).await,
            EngineCommand::CancelTotpEnable => self.mutate_and_notify(|c| {
                c.snapshot.pending_totp_setup = None;
            }),
            EngineCommand::ClearTotpBackup => self.mutate_and_notify(|c| {
                c.snapshot.last_totp_backup = None;
            }),
            EngineCommand::DisableTotp { otp } => self.handle_disable_totp(&otp).await,
            EngineCommand::ChangePassword {
                old_password,
                new_password,
            } => {
                self.handle_change_password(old_password, new_password)
                    .await
            }
            EngineCommand::ChangeAccountEmail {
                current_password,
                new_email,
            } => {
                self.handle_change_account_email(current_password, &new_email)
                    .await
            }
            EngineCommand::SendAccountEmailOtp => self.handle_send_account_email_otp().await,
            EngineCommand::VerifyAccountEmailOtp { otp } => {
                self.handle_verify_account_email_otp(&otp).await
            }
            EngineCommand::RefreshAnnouncements => self.handle_refresh_announcements(false).await,
            EngineCommand::MarkNoticeRead { notice_id } => self.handle_mark_notice_read(&notice_id),
            EngineCommand::MarkAllNoticesRead => self.handle_mark_all_notices_read(),
            EngineCommand::ExportAliasesCsv => self.handle_export_aliases_csv().await,
            EngineCommand::ClearExportedCsv => self.mutate_and_notify(|c| {
                c.snapshot.last_exported_csv = None;
            }),
            EngineCommand::ImportAliasesCsv { csv_bytes } => {
                self.handle_import_aliases_csv(&csv_bytes).await
            }
            EngineCommand::ClearImportResult => self.mutate_and_notify(|c| {
                c.snapshot.last_import_result = None;
            }),
            EngineCommand::CheckAppUpdate {
                manifest_url,
                current_version,
            } => {
                self.handle_check_app_update(&manifest_url, &current_version)
                    .await
            }
            EngineCommand::ClearUpdateCheck => self.mutate_and_notify(|c| {
                c.snapshot.update_check = None;
            }),
            EngineCommand::FetchWildcardDomainInfo { domain } => {
                self.handle_fetch_wildcard_domain_info(&domain).await
            }
            EngineCommand::ClearWildcardDomainInfo => self.mutate_and_notify(|c| {
                c.snapshot.wildcard_domain_info = None;
            }),
            EngineCommand::RefreshCredentials => self.handle_refresh_credentials().await,
            EngineCommand::DeleteCredential { credential_id } => {
                self.handle_delete_credential(&credential_id).await
            }
            EngineCommand::RequestAccountDeletion { current_password } => {
                self.handle_request_account_deletion(current_password).await
            }
            EngineCommand::CancelAccountDeletion => self.mutate_and_notify(|c| {
                c.snapshot.pending_delete_account_otp = None;
            }),
            EngineCommand::ConfirmAccountDeletion { otp } => {
                self.handle_confirm_account_deletion(&otp).await
            }
            EngineCommand::RefreshStats => self.handle_refresh_stats().await,
            EngineCommand::SaveAliasContact {
                alias_id,
                target_email,
                display_name,
            } => self.handle_save_alias_contact(&alias_id, &target_email, &display_name),
            EngineCommand::DeleteAliasContact { contact_id } => {
                self.handle_delete_alias_contact(&contact_id)
            }
            EngineCommand::SetUiPreferences {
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
            } => self.handle_set_ui_preferences(UiPreferences {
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
            }),
            EngineCommand::SetAlertPreferences {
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
            } => self.handle_set_alert_preferences(AlertPreferences {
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
            }),
            EngineCommand::SetAliasLabel {
                alias_id,
                color_index,
                tags,
            } => self.handle_set_alias_label(&alias_id, color_index, &tags),
            EngineCommand::SwitchTab(tab) => self.handle_switch_tab(tab).await,
            EngineCommand::SignOut => self.handle_sign_out().await,
            EngineCommand::DismissBanner => self.mutate_and_notify(|c| {
                c.snapshot.error_banner = None;
            }),
            EngineCommand::DismissSnackbar => self.mutate_and_notify(|c| {
                c.snapshot.snackbar = None;
            }),
        }
    }

    fn active_client(&self) -> Option<Arc<MailxClient>> {
        self.core.read().ok().and_then(|c| c.client.clone())
    }

    fn client_and_bulk_ids(&self) -> (Option<Arc<MailxClient>>, Vec<String>) {
        match self.core.read() {
            Ok(c) => (c.client.clone(), c.snapshot.selected_bulk_ids.clone()),
            Err(_) => (None, Vec::new()),
        }
    }

    fn persist_aliases_snapshot(&self) {
        let aliases = match self.core.read() {
            Ok(c) => c.all_aliases.clone(),
            Err(_) => return,
        };
        let vault = Arc::clone(&self.vault);
        if let Ok(handle) = tokio::runtime::Handle::try_current() {
            handle.spawn_blocking(move || {
                let _ = vault.replace_aliases(&aliases);
            });
        } else {
            let _ = vault.replace_aliases(&aliases);
        }
    }

    fn persist_alias_contacts_snapshot(&self) {
        if let Ok(c) = self.core.read() {
            let _ = self.vault.save_alias_contacts(&c.all_alias_contacts);
        }
    }

    fn set_busy(&self, busy: bool) {
        self.mutate_and_notify(|c| {
            c.snapshot.is_busy = busy;
            if busy {
                c.snapshot.error_banner = None;
            }
        });
    }

    fn set_error(&self, msg: String) {
        self.mutate_and_notify(|c| {
            c.snapshot.is_busy = false;
            c.snapshot.error_banner = Some(msg);
        });
    }

    fn push_snack(&self, message: String, is_error: bool) {
        let id = self.snack_seq.fetch_add(1, Ordering::Relaxed);
        self.mutate_and_notify(|c| {
            c.snapshot.snackbar = Some(SnackbarSnapshot {
                id,
                message,
                is_error,
            });
        });
    }

    fn mutate_and_notify<F: FnOnce(&mut CoreData)>(&self, f: F) {
        let snapshot = {
            let Ok(mut guard) = self.core.write() else {
                return;
            };
            f(&mut guard);
            guard.snapshot.clone()
        };
        if let Ok(observers) = self.observers.read() {
            for obs in observers.iter() {
                obs.on_state_changed(snapshot.clone());
            }
        }
    }

    fn notify_all(&self) {
        let snapshot = self.current_state();
        if let Ok(observers) = self.observers.read() {
            for obs in observers.iter() {
                obs.on_state_changed(snapshot.clone());
            }
        }
    }
}

fn prefs_to_snapshot(p: UiPreferences) -> UiPrefsSnapshot {
    let p = p.sanitized();
    UiPrefsSnapshot {
        theme_mode: p.theme_mode,
        theme_palette: p.theme_palette,
        app_icon: p.app_icon,
        app_lock_enabled: p.app_lock_enabled,
        screenshot_protection: p.screenshot_protection,
        reduced_motion: p.reduced_motion,
        alias_card_style: p.alias_card_style,
        show_recessed_copy_bar: p.show_recessed_copy_bar,
        show_card_telemetry_bar: p.show_card_telemetry_bar,
        snackbar_style: p.snackbar_style,
        create_alias_style: p.create_alias_style,
        privacy_mask_enabled: p.privacy_mask_enabled,
        auto_clear_clipboard_enabled: p.auto_clear_clipboard_enabled,
        auto_clear_clipboard_seconds: p.auto_clear_clipboard_seconds,
    }
}

fn alert_prefs_to_snapshot(p: AlertPreferences) -> AlertPrefsSnapshot {
    let p = p.sanitized();
    AlertPrefsSnapshot {
        enabled: p.enabled,
        interval_minutes: p.interval_minutes,
        pinned_only: p.pinned_only,
        notify_forwards: p.notify_forwards,
        notify_blocks: p.notify_blocks,
        notify_bounces: p.notify_bounces,
        notify_service_notices: p.notify_service_notices,
        spam_burst_only: p.spam_burst_only,
        hide_alias_in_notification: p.hide_alias_in_notification,
        subscription_expiry_reminder: p.subscription_expiry_reminder,
    }
}

fn subscription_to_snapshot(s: Subscription) -> SubscriptionSnapshot {
    let summary = summarize_subscription(&s, Utc::now());
    SubscriptionSnapshot {
        account_id: s.id,
        sub_type: s.sub_type,
        status: s.status,
        tier: s.tier,
        active_until_iso: s.active_until.map(|t| t.to_rfc3339()).unwrap_or_default(),
        outage: s.outage,
        terminated: s.terminated,
        terminated_at_iso: s.terminated_at.map(|t| t.to_rfc3339()).unwrap_or_default(),
        plan_label: summary.plan_label,
        status_label: summary.status_label,
        formatted_expiry: summary.formatted_expiry,
        days_remaining: summary.days_remaining,
        urgency: summary.urgency,
        should_warn_14d: summary.should_warn_14d,
        should_warn_3d: summary.should_warn_3d,
    }
}

fn defaults_to_snapshot(d: &DefaultsResponse) -> DefaultsSnapshot {
    DefaultsSnapshot {
        default_domain: d.domain.clone(),
        built_in_domains: d.domains.clone(),
        custom_domains: d
            .custom_domains
            .iter()
            .map(|cd| CustomDomainOptionSnapshot {
                id: cd.id.clone(),
                name: cd.name.clone(),
                enabled: cd.enabled,
            })
            .collect(),
        default_recipient: d.recipient.clone(),
        verified_recipients: d.recipients.clone(),
        default_alias_format: AliasFormat::from_wire(&d.alias_format),
        default_from_name: d.from_name.clone(),
    }
}

fn alias_to_row_snapshot(
    a: &Alias,
    labels: &BTreeMap<String, AliasLabel>,
    now: DateTime<Utc>,
) -> AliasRowSnapshot {
    let (local_part, domain) = a.local_and_domain();
    let label = labels.get(&a.id);
    AliasRowSnapshot {
        id: a.id.clone(),
        email: a.name.clone(),
        masked_email: mask_alias_email(&a.name),
        local_part: local_part.to_string(),
        domain: domain.to_string(),
        note: a.description.clone(),
        recipients: a.recipients.clone(),
        from_name: a.from_name.clone(),
        enabled: a.enabled,
        pinned: a.pinned,
        paused: a.is_paused_at(now),
        paused_until_iso: a.paused_until.map(|t| t.to_rfc3339()).unwrap_or_default(),
        deleted: a.is_deleted(),
        wildcard: a.wildcard,
        origin: a.origin as i32,
        is_custom_domain: a.is_custom_domain,
        domain_issue: a.is_domain_issue(),
        can_forget_permanently: a.can_forget_permanently(),
        forwards: a.stats.forwards,
        blocks: a.stats.blocks,
        replies: a.stats.replies,
        sends: a.stats.sends,
        created_at_epoch: a.created_at.map(|t| t.timestamp()).unwrap_or(0),
        label_color: label.map(|l| l.color_index).unwrap_or(0),
        label_tags: label.map(|l| l.tags.clone()).unwrap_or_default(),
    }
}

fn recompute_selected_alias(core: &mut CoreData) {
    let now = Utc::now();
    core.snapshot.selected_alias = core
        .snapshot
        .selected_alias_id
        .as_ref()
        .and_then(|id| core.all_aliases.iter().find(|a| &a.id == id))
        .map(|a| alias_to_row_snapshot(a, &core.all_alias_labels, now));
}

fn recompute_recipients(core: &mut CoreData) {
    let mut rows: Vec<RecipientSnapshot> = core
        .all_recipients
        .iter()
        .map(|r| RecipientSnapshot {
            id: r.id.clone(),
            email: r.email.clone(),
            is_active: r.is_active,
            has_pgp_key: !r.pgp_key.is_empty(),
            pgp_key_hash: r.pgp_key.clone(),
            pgp_enabled: r.pgp_enabled,
            pgp_inline: r.pgp_inline,
        })
        .collect();
    rows.sort_by(|a, b| {
        b.is_active
            .cmp(&a.is_active)
            .then_with(|| a.email.cmp(&b.email))
    });
    core.snapshot.recipients = rows;

    // Keep verified recipient list in defaults fresh when recipients load
    let verified: Vec<String> = core
        .all_recipients
        .iter()
        .filter(|r| r.is_active)
        .map(|r| r.email.clone())
        .collect();
    if !verified.is_empty() {
        core.snapshot.defaults.verified_recipients = verified;
    }
    recompute_hygiene_audit(core);
}

fn recompute_visible_aliases(core: &mut CoreData) {
    let now = Utc::now();
    let mut total = 0u32;
    let mut active = 0u32;
    let mut paused = 0u32;
    let mut pinned = 0u32;
    let mut trash = 0u32;

    for a in &core.all_aliases {
        if a.is_deleted() {
            trash += 1;
        } else {
            total += 1;
            if a.is_paused_at(now) {
                paused += 1;
            } else if a.enabled {
                active += 1;
            }
            if a.pinned {
                pinned += 1;
            }
        }
    }

    let filtered = filter_aliases_locally_with_labels(
        &core.all_aliases,
        &core.all_alias_labels,
        &core.snapshot.search_query,
        core.snapshot.active_filter,
        core.snapshot.active_sort,
        now,
    );

    // Unfiltered non-deleted alias projection for home-screen widgets (newest first),
    // immune to temporary in-app search queries or Trash/Paused filter tabs.
    let mut widget_rows: Vec<&Alias> = core
        .all_aliases
        .iter()
        .filter(|a| !a.is_deleted())
        .collect();
    widget_rows.sort_by(|a, b| {
        b.created_at
            .cmp(&a.created_at)
            .then_with(|| a.name.to_lowercase().cmp(&b.name.to_lowercase()))
    });

    core.snapshot.total_aliases = total;
    core.snapshot.active_count = active;
    core.snapshot.paused_count = paused;
    core.snapshot.pinned_count = pinned;
    core.snapshot.trash_count = trash;
    core.snapshot.visible_aliases = filtered
        .iter()
        .map(|a| alias_to_row_snapshot(a, &core.all_alias_labels, now))
        .collect();
    core.snapshot.widget_aliases = widget_rows
        .into_iter()
        .take(40)
        .map(|a| alias_to_row_snapshot(a, &core.all_alias_labels, now))
        .collect();
}

fn recompute_stats(core: &mut CoreData) {
    // 1. Domain breakdown derived from non-deleted aliases (works in both FullWeb & AccessKey modes)
    let mut domain_map: BTreeMap<String, (u32, i64, i64, i64)> = BTreeMap::new();
    for a in core.all_aliases.iter().filter(|a| !a.is_deleted()) {
        let (_, dom) = a.local_and_domain();
        if dom.is_empty() {
            continue;
        }
        let entry = domain_map.entry(dom.to_string()).or_insert((0, 0, 0, 0));
        entry.0 += 1;
        entry.1 += a.stats.forwards;
        entry.2 += a.stats.blocks;
        entry.3 += a.stats.forwards + a.stats.blocks + a.stats.replies + a.stats.sends;
    }
    let mut domain_breakdown: Vec<DomainTrafficSnapshot> = domain_map
        .into_iter()
        .map(
            |(domain, (alias_count, forwards, blocks, total))| DomainTrafficSnapshot {
                domain,
                alias_count,
                forwards,
                blocks,
                total,
            },
        )
        .collect();
    domain_breakdown.sort_by(|a, b| {
        b.total
            .cmp(&a.total)
            .then_with(|| b.alias_count.cmp(&a.alias_count))
            .then_with(|| a.domain.cmp(&b.domain))
    });

    // 2. Last-7-days UTC buckets (oldest -> today)
    let today = Utc::now().date_naive();
    let mut buckets: Vec<DailyStatBucketSnapshot> = (0..7)
        .rev()
        .map(|offset| {
            let date = today - Duration::days(offset);
            DailyStatBucketSnapshot {
                day_label: short_weekday(date.weekday()).to_string(),
                date_iso: date.format("%Y-%m-%d").to_string(),
                forwards: 0,
                blocks: 0,
                replies: 0,
                sends: 0,
            }
        })
        .collect();

    let mut total_7d_forwards = 0i64;
    let mut total_7d_blocks = 0i64;
    let mut total_7d_replies = 0i64;
    let mut total_7d_sends = 0i64;

    if let Some(ref s) = core.server_stats {
        for msg in &s.messages {
            let date_iso = msg.created_at.date_naive().format("%Y-%m-%d").to_string();
            let kind = MessageType::try_from(msg.msg_type).ok();
            if let Some(bucket) = buckets.iter_mut().find(|b| b.date_iso == date_iso) {
                match kind {
                    Some(MessageType::Forward) => {
                        bucket.forwards += 1;
                        total_7d_forwards += 1;
                    }
                    Some(MessageType::Block) => {
                        bucket.blocks += 1;
                        total_7d_blocks += 1;
                    }
                    Some(MessageType::Reply) => {
                        bucket.replies += 1;
                        total_7d_replies += 1;
                    }
                    Some(MessageType::Send) => {
                        bucket.sends += 1;
                        total_7d_sends += 1;
                    }
                    _ => {}
                }
            }
        }
        core.snapshot.stats = StatsSnapshot {
            has_server_stats: true,
            aliases_count: s.aliases,
            total_90d_forwards: s.forwards,
            total_90d_blocks: s.blocks,
            total_90d_replies: s.replies,
            total_90d_sends: s.sends,
            total_7d_forwards,
            total_7d_blocks,
            total_7d_replies,
            total_7d_sends,
            daily_7d: buckets,
            domain_breakdown,
        };
    } else {
        core.snapshot.stats = StatsSnapshot {
            has_server_stats: false,
            aliases_count: core.snapshot.total_aliases as i64,
            daily_7d: buckets,
            domain_breakdown,
            ..StatsSnapshot::default()
        };
    }
}

fn short_weekday(wd: chrono::Weekday) -> &'static str {
    match wd {
        chrono::Weekday::Mon => "Mon",
        chrono::Weekday::Tue => "Tue",
        chrono::Weekday::Wed => "Wed",
        chrono::Weekday::Thu => "Thu",
        chrono::Weekday::Fri => "Fri",
        chrono::Weekday::Sat => "Sat",
        chrono::Weekday::Sun => "Sun",
    }
}

fn compute_fallback_pause_until(value: u32, unit: PauseUnit) -> DateTime<Utc> {
    let v = i64::from(value);
    let delta = match unit {
        PauseUnit::Hours => Duration::hours(v),
        PauseUnit::Days => Duration::days(v),
        PauseUnit::Weeks => Duration::weeks(v),
    };
    Utc::now() + delta
}

fn dns_config_to_snapshot(cfg: &DnsConfig) -> DnsConfigSnapshot {
    DnsConfigSnapshot {
        verify: cfg.verify.clone(),
        domain: cfg.domain.clone(),
        dkim_selectors: cfg.dkim_selectors.clone(),
        mx_hosts: cfg.mx_hosts.clone(),
    }
}

fn settings_to_snapshot(s: &AccountSettings) -> AccountSettingsSnapshot {
    AccountSettingsSnapshot {
        has_loaded: true,
        domain: s.domain.clone(),
        recipient: s.recipient.clone(),
        from_name: s.from_name.clone(),
        alias_format: AliasFormat::from_wire(&s.alias_format),
        log_issues: s.log_issues,
        remove_header: s.remove_header,
        list_unsubscribe_behaviour: s.list_unsubscribe_behaviour,
        block_trackers: s.block_trackers,
    }
}

fn recompute_domains(core: &mut CoreData) {
    let mut rows: Vec<CustomDomainSnapshot> = core
        .all_domains
        .iter()
        .map(|d| CustomDomainSnapshot {
            id: d.id.clone(),
            name: d.name.clone(),
            description: d.description.clone(),
            recipient: d.recipient.clone(),
            from_name: d.from_name.clone(),
            enabled: d.enabled,
            catch_all: d.catch_all,
            create_alias: d.create_alias,
            health: d.health(),
            owner_verified: d.owner_verified_at.is_some(),
            mx_verified: d.mx_verified_at.is_some(),
            send_verified: d.send_verified_at.is_some(),
        })
        .collect();
    rows.sort_by(|a, b| a.name.cmp(&b.name));
    core.snapshot.domains = rows;
    recompute_hygiene_audit(core);
}

fn recompute_blocklist(core: &mut CoreData) {
    let mut rows: Vec<BlocklistItemSnapshot> = core
        .all_blocklist
        .iter()
        .map(|item| BlocklistItemSnapshot {
            id: item.id.clone(),
            item_type: item.item_type,
            value: item.value.clone(),
            blocked: item.blocked,
        })
        .collect();
    rows.sort_by(|a, b| {
        b.blocked
            .cmp(&a.blocked)
            .then_with(|| a.value.cmp(&b.value))
    });
    core.snapshot.blocklist = rows;
}

fn recompute_delivery_logs(core: &mut CoreData) {
    let mut rows: Vec<DeliveryLogSnapshot> = core
        .all_logs
        .iter()
        .map(|log| {
            let diag = diagnose_smtp_bounce(&log.log_type, &log.status, &log.message);
            DeliveryLogSnapshot {
                id: log.id.clone(),
                created_at_iso: log
                    .created_at
                    .or(log.attempted_at)
                    .map(|t| t.to_rfc3339())
                    .unwrap_or_default(),
                attempted_at_iso: log.attempted_at.map(|t| t.to_rfc3339()).unwrap_or_default(),
                log_type: log.log_type.clone(),
                from: log.from.clone(),
                destination: log.destination.clone(),
                message: log.message.clone(),
                status: log.status.clone(),
                remote_mta: log.remote_mta.clone(),
                diagnosis_code: diag.code,
                diagnosis_title: diag.title,
                diagnosis_summary: diag.plain_summary,
                diagnosis_action: diag.suggested_action,
            }
        })
        .collect();
    rows.sort_by(|a, b| b.created_at_iso.cmp(&a.created_at_iso));
    core.snapshot.delivery_logs = rows;
}

fn recompute_hygiene_audit(core: &mut CoreData) {
    let report = run_offline_hygiene_audit(
        &core.all_aliases,
        &core.all_domains,
        &core.all_recipients,
        Utc::now(),
    );
    let map_issue = |i: nythe_domain::HygieneIssue| HygieneIssueSnapshot {
        kind: i.kind,
        target_id: i.target_id,
        title: i.title,
        detail: i.detail,
        count: i.count,
    };
    core.snapshot.hygiene_audit = HygieneAuditSnapshot {
        total_issues: report.total_issues,
        spam_magnets: report.spam_magnets.into_iter().map(map_issue).collect(),
        dormant_aliases: report.dormant_aliases.into_iter().map(map_issue).collect(),
        domain_issues: report.domain_issues.into_iter().map(map_issue).collect(),
        recipients_without_pgp: report
            .recipients_without_pgp
            .into_iter()
            .map(map_issue)
            .collect(),
    };
}

fn recompute_announcements(core: &mut CoreData) {
    let mut unread = 0u32;
    let rows: Vec<AnnouncementSnapshot> = core
        .all_notices
        .iter()
        .map(|n| {
            let is_read = core.read_notice_ids.contains(&n.id);
            if !is_read {
                unread = unread.saturating_add(1);
            }
            let flat_body = n
                .blocks
                .iter()
                .map(|b| b.text.as_str())
                .collect::<Vec<_>>()
                .join("\n\n");
            AnnouncementSnapshot {
                id: n.id.clone(),
                title: n.title.clone(),
                date_label: n.date_label.clone(),
                category: n.category.clone(),
                excerpt: n.excerpt.clone(),
                body: if flat_body.is_empty() {
                    n.excerpt.clone()
                } else {
                    flat_body
                },
                blocks: n
                    .blocks
                    .iter()
                    .map(|b| NoticeBlockSnapshot {
                        kind: b.kind,
                        text: b.text.clone(),
                        url: b.url.clone(),
                    })
                    .collect(),
                link: n.link.clone(),
                is_read,
            }
        })
        .collect();
    core.snapshot.announcements = rows;
    core.snapshot.unread_notices_count = unread;
}

fn recompute_rules(core: &mut CoreData) {
    let mut rows: Vec<RuleSnapshot> = core
        .all_rules
        .iter()
        .map(|r| RuleSnapshot {
            id: r.id.clone(),
            name: r.name.clone(),
            order: r.order,
            operator: r.operator.clone(),
            conditions: r
                .conditions
                .iter()
                .map(|c| RuleConditionSnapshot {
                    cond_type: c.cond_type.clone(),
                    match_mode: c.match_mode.clone(),
                    values: c.values.clone(),
                })
                .collect(),
            actions: r
                .actions
                .iter()
                .map(|a| RuleActionSnapshot {
                    action_type: a.action_type.clone(),
                    value: a.value.clone(),
                })
                .collect(),
            forwards: r.forwards,
            replies: r.replies,
            sends: r.sends,
            active: r.active,
            applied: r.applied,
            invalid_recipients: r.invalid_recipients,
        })
        .collect();
    rows.sort_by_key(|r| r.order);
    core.snapshot.rules = rows;
}

fn recompute_access_keys(core: &mut CoreData) {
    let mut rows: Vec<AccessKeySnapshot> = core
        .all_access_keys
        .iter()
        .map(|k| AccessKeySnapshot {
            id: k.id.clone(),
            name: k.name.clone(),
            created_at_iso: k.created_at.map(|t| t.to_rfc3339()).unwrap_or_default(),
            expires_at_iso: k.expires_at.map(|t| t.to_rfc3339()).unwrap_or_default(),
        })
        .collect();
    rows.sort_by(|a, b| b.created_at_iso.cmp(&a.created_at_iso));
    core.snapshot.access_keys = rows;
}

fn recompute_alias_contacts(core: &mut CoreData) {
    let alias_emails: BTreeMap<&str, &str> = core
        .all_aliases
        .iter()
        .map(|a| (a.id.as_str(), a.name.as_str()))
        .collect();
    let mut rows: Vec<AliasContactSnapshot> = core
        .all_alias_contacts
        .iter()
        .map(|ct| {
            let reverse_address = alias_emails
                .get(ct.alias_id.as_str())
                .and_then(|alias_email| {
                    build_send_from_alias_address(alias_email, &ct.target_email).ok()
                })
                .unwrap_or_default();
            AliasContactSnapshot {
                id: ct.id.clone(),
                alias_id: ct.alias_id.clone(),
                target_email: ct.target_email.clone(),
                display_name: ct.display_name.clone(),
                reverse_address,
                last_used_iso: ct.last_used_iso.clone(),
            }
        })
        .collect();
    rows.sort_by(|a, b| b.last_used_iso.cmp(&a.last_used_iso));
    core.snapshot.alias_contacts = rows;
}

#[cfg(test)]
mod tests {
    use super::*;
    use nythe_domain::{AliasOrigin, AliasStats, StatMessage};

    #[test]
    fn recompute_stats_builds_7d_buckets_and_sorted_domain_breakdown() {
        let now = Utc::now();
        let mut core = CoreData {
            snapshot: AppSnapshot::default(),
            all_aliases: vec![
                Alias {
                    id: "a1".into(),
                    created_at: Some(now),
                    deleted_at: None,
                    name: "shop@mailx.net".into(),
                    enabled: true,
                    description: String::new(),
                    recipients: "me@example.com".into(),
                    from_name: String::new(),
                    wildcard: false,
                    origin: AliasOrigin::Manual,
                    pinned: false,
                    paused_until: None,
                    stats: AliasStats {
                        forwards: 10,
                        blocks: 2,
                        replies: 1,
                        sends: 1,
                    },
                    is_custom_domain: false,
                    is_domain_verified: None,
                    is_domain_enabled: true,
                },
                Alias {
                    id: "a2".into(),
                    created_at: Some(now),
                    deleted_at: None,
                    name: "work@custom.dev".into(),
                    enabled: true,
                    description: String::new(),
                    recipients: "me@example.com".into(),
                    from_name: String::new(),
                    wildcard: false,
                    origin: AliasOrigin::Manual,
                    pinned: false,
                    paused_until: None,
                    stats: AliasStats {
                        forwards: 30,
                        blocks: 5,
                        replies: 0,
                        sends: 0,
                    },
                    is_custom_domain: true,
                    is_domain_verified: Some(true),
                    is_domain_enabled: true,
                },
            ],
            all_alias_contacts: vec![AliasContact {
                id: "ct-1".into(),
                alias_id: "a1".into(),
                target_email: "support@example.org".into(),
                display_name: "Support Desk".into(),
                last_used_iso: "2026-12-09T03:00:00Z".into(),
            }],
            all_alias_labels: BTreeMap::new(),
            all_recipients: Vec::new(),
            all_domains: Vec::new(),
            all_blocklist: Vec::new(),
            all_logs: Vec::new(),
            all_rules: Vec::new(),
            all_access_keys: Vec::new(),
            all_notices: Vec::new(),
            read_notice_ids: BTreeSet::new(),
            recipients_loaded: false,
            domains_loaded: false,
            blocklist_loaded: false,
            rules_loaded: false,
            logs_loaded: false,
            server_stats: Some(UserStats {
                forwards: 40,
                blocks: 7,
                replies: 1,
                sends: 1,
                aliases: 2,
                messages: vec![
                    StatMessage {
                        created_at: now,
                        msg_type: 0,
                    },
                    StatMessage {
                        created_at: now,
                        msg_type: 1,
                    },
                    StatMessage {
                        created_at: now - Duration::days(2),
                        msg_type: 2,
                    },
                ],
            }),
            client: None,
            pending_totp: None,
        };

        recompute_stats(&mut core);
        recompute_alias_contacts(&mut core);
        let st = &core.snapshot.stats;
        assert!(st.has_server_stats);
        assert_eq!(st.daily_7d.len(), 7);
        assert_eq!(st.total_7d_forwards, 1);
        assert_eq!(st.total_7d_blocks, 1);
        assert_eq!(st.total_7d_replies, 1);
        assert_eq!(st.total_90d_forwards, 40);
        assert_eq!(st.domain_breakdown.len(), 2);
        assert_eq!(st.domain_breakdown[0].domain, "custom.dev");
        assert_eq!(st.domain_breakdown[0].total, 35);
        assert_eq!(st.domain_breakdown[1].domain, "mailx.net");
        assert_eq!(st.domain_breakdown[1].total, 14);
        assert_eq!(core.snapshot.alias_contacts.len(), 1);
        assert_eq!(
            core.snapshot.alias_contacts[0].reverse_address,
            "shop+support=example.org@mailx.net"
        );
    }

    #[tokio::test]
    #[allow(clippy::expect_used)]
    async fn preview26_session_expiry_preserves_local_data_and_persists_read_notices() {
        let dir = std::env::temp_dir().join(format!(
            "nythe_engine_p26_{}",
            Utc::now().timestamp_nanos_opt().unwrap_or(0)
        ));
        let db = dir.join("vault.db");
        let dek = [0x5Au8; 32];
        let engine = NytheEngine::open(&db, &dek).expect("open engine");

        engine
            .vault
            .save_session(&PersistedSession {
                kind: PersistedSessionKind::FullWeb,
                server_url: DEFAULT_MAILX_API_URL.into(),
                secret_token: SecretString::new("authn-secret-token"),
            })
            .expect("save session");

        engine
            .dispatch(EngineCommand::SaveAliasContact {
                alias_id: "alias-42".into(),
                target_email: "billing@vendor.example".into(),
                display_name: "Billing".into(),
            })
            .await;
        engine
            .dispatch(EngineCommand::SetAliasLabel {
                alias_id: "alias-42".into(),
                color_index: 4,
                tags: vec!["Finance".into(), "Bills".into()],
            })
            .await;
        engine
            .dispatch(EngineCommand::MarkNoticeRead {
                notice_id: "release-1|nov 11, 2026".into(),
            })
            .await;
        assert_eq!(
            engine.vault.load_read_notice_ids().expect("read notices"),
            vec!["release-1|nov 11, 2026"]
        );

        // 401 session expiry must clear ONLY the session, preserving contacts & labels
        engine.handle_session_expired();
        assert!(engine.vault.load_session().expect("session").is_none());
        assert_eq!(
            engine.vault.load_alias_contacts().expect("contacts").len(),
            1
        );
        assert_eq!(
            engine
                .vault
                .load_alias_labels()
                .expect("labels")
                .get("alias-42")
                .map(|l| l.color_index),
            Some(4)
        );

        // Explicit SignOut wipes the entire vault cleanly
        engine.dispatch(EngineCommand::SignOut).await;
        assert!(
            engine
                .vault
                .load_alias_contacts()
                .expect("wiped contacts")
                .is_empty()
        );
        assert!(
            engine
                .vault
                .load_alias_labels()
                .expect("wiped labels")
                .is_empty()
        );

        let _ = std::fs::remove_dir_all(&dir);
    }
}
