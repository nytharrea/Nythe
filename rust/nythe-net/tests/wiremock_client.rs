use nythe_domain::SecretString;
use nythe_net::{LoginOutcome, MailxApiError, MailxClient, SessionScope};
use wiremock::matchers::{body_json, header, method, path, query_param};
use wiremock::{Mock, MockServer, ResponseTemplate};

#[tokio::test]
async fn cleartext_http_is_blocked_in_production_constructor() {
    let err = MailxClient::new("http://api.mailx.net").err();
    assert_eq!(err, Some(MailxApiError::CleartextHttpBlocked));
}

#[tokio::test]
async fn login_70001_totp_and_cookie_capture() {
    let server = MockServer::start().await;

    // 1. First login without OTP -> HTTP 400 + code 70001
    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(400)
                .set_body_string(r#"{"message":"TOTP code required","code":70001}"#),
        )
        .up_to_n_times(1)
        .mount(&server)
        .await;

    // 2. Second login with OTP -> HTTP 200 + Set-Cookie: authn=...
    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_abc123; Path=/; HttpOnly; Secure")
                .set_body_string(r#"{"message":"Login successful"}"#),
        )
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");

    let step1 = client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("totp challenge");
    assert_eq!(step1, LoginOutcome::TotpRequired);
    assert_eq!(client.current_scope(), SessionScope::Unauthenticated);

    let step2 = client
        .login("user@example.com", &pass, "123456", true)
        .await
        .expect("authenticated");
    assert!(matches!(step2, LoginOutcome::Authenticated { .. }));
    assert_eq!(client.current_scope(), SessionScope::FullWeb);
}

#[tokio::test]
async fn access_key_mode_uses_bearer_and_blocks_full_session_routes() {
    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/api/authenticate"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"token":"api_bearer_xyz","domain":"mailx.net","domains":["mailx.net"],"custom_domains":[],"recipient":"me@example.com","recipients":["me@example.com"],"alias_format":"random_words"}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/api/aliases"))
        .and(header("authorization", "Bearer api_bearer_xyz"))
        .and(query_param("limit", "1000"))
        .and(query_param("page", "1"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"aliases":[{"id":"a1","name":"misty.pine@mailx.net","enabled":true,"pinned":true,"description":"Dev","recipients":"me@example.com","origin":0,"is_custom_domain":false,"is_domain_enabled":true,"stats":{"forwards":12,"blocks":1,"replies":2,"sends":3}}],"total":1}"#,
        ))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let key = SecretString::new(format!("{}.{}", "a".repeat(36), "b".repeat(48)));

    let auth = client
        .authenticate_access_key(&key)
        .await
        .expect("access key auth");
    assert_eq!(auth.domain, "mailx.net");
    assert_eq!(client.current_scope(), SessionScope::AccessKeyApi);

    // Calling FullSession-only GET /v1/user MUST be rejected locally by EndpointScope
    let blocked = client.get_user().await;
    assert!(matches!(blocked, Err(MailxApiError::ScopeViolation(_))));

    // Calling AccessKey-allowed /v1/api/aliases succeeds with Bearer header
    let aliases = client.get_all_aliases().await.expect("aliases");
    assert_eq!(aliases.len(), 1);
    assert_eq!(aliases[0].name, "misty.pine@mailx.net");
}

#[tokio::test]
async fn delete_access_key_handles_empty_200_ok_body() {
    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_del; Path=/; HttpOnly")
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/accesskeys/ak-1"))
        .and(header("cookie", "authn=tok_del"))
        .respond_with(ResponseTemplate::new(200))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");
    // Must succeed even though response body is 0 bytes!
    client
        .delete_access_key("ak-1")
        .await
        .expect("empty 200 ok");
}

#[tokio::test]
async fn phase2_alias_crud_pause_and_bulk_actions() {
    use nythe_domain::{AliasFormat, AliasPauseReq, CreateAliasDraft, WildcardDelimiter};

    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_p2; Path=/; HttpOnly")
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/alias"))
        .and(header("cookie", "authn=tok_p2"))
        .respond_with(ResponseTemplate::new(201).set_body_string(
            r#"{"message":"Alias created successfully.","alias":{"id":"al-new","name":"crisp.cedar42@mailx.net","enabled":true,"description":"Stripe","recipients":"me@example.com","from_name":"Alex","origin":0,"is_custom_domain":false,"is_domain_enabled":true,"stats":{"forwards":0,"blocks":0,"replies":0,"sends":0}}}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/alias/al-new/pause"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"message":"Alias paused.","paused_until":"2026-12-09T12:00:00Z"}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/alias/al-new/pause"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/alias/al-new"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"deleted"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/alias/restore/al-new"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"restored"}"#))
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/alias/forget/al-new"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"forgotten"}"#))
        .mount(&server)
        .await;

    for bulk_ep in [
        "/v1/aliases/bulk/enable",
        "/v1/aliases/bulk/pin",
        "/v1/aliases/bulk/delete",
        "/v1/aliases/bulk/restore",
        "/v1/aliases/bulk/forget",
    ] {
        Mock::given(method("POST"))
            .and(path(bulk_ep))
            .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
            .mount(&server)
            .await;
    }

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let created = client
        .create_alias(&CreateAliasDraft {
            domain: "mailx.net".into(),
            is_custom_domain: false,
            format: AliasFormat::Words,
            enabled: true,
            description: "Stripe".into(),
            recipients: "me@example.com".into(),
            from_name: "Alex".into(),
            local_part: String::new(),
            wildcard_local_part: String::new(),
            wildcard_delimiter: WildcardDelimiter::Plus,
        })
        .await
        .expect("create alias");
    assert_eq!(created.id, "al-new");
    assert_eq!(created.name, "crisp.cedar42@mailx.net");

    let paused = client
        .pause_alias("al-new", &AliasPauseReq::one_day())
        .await
        .expect("pause alias");
    assert_eq!(paused.paused_until, "2026-12-09T12:00:00Z");

    client.unpause_alias("al-new").await.expect("unpause");
    client.delete_alias("al-new").await.expect("soft delete");
    client.restore_alias("al-new").await.expect("restore");
    client.forget_alias("al-new").await.expect("forget");

    let ids = vec!["al-new".to_string()];
    client
        .bulk_set_enabled(&ids, false)
        .await
        .expect("bulk enable");
    client.bulk_set_pinned(&ids, true).await.expect("bulk pin");
    client.bulk_delete(&ids).await.expect("bulk delete");
    client.bulk_restore(&ids).await.expect("bulk restore");
    client.bulk_forget(&ids).await.expect("bulk forget");
}

#[tokio::test]
async fn phase2_recipients_crud_and_user_stats() {
    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_rcp; Path=/; HttpOnly")
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/recipients"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"[{"id":"rcp-1","email":"me@proton.me","is_active":true,"pgp_key":"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef","pgp_enabled":true,"pgp_inline":false}]"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/recipient"))
        .respond_with(ResponseTemplate::new(201).set_body_string(r#"{"message":"added"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/recipient/sendotp/rcp-2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"sent"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/recipient/activate/rcp-2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"activated"}"#))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/recipient"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"updated"}"#))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/recipient/delete/rcp-2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"deleted"}"#))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/user/stats"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"forwards":142,"blocks":19,"replies":14,"sends":7,"aliases":12,"messages":[{"created_at":"2026-12-08T10:00:00Z","type":0},{"created_at":"2026-12-08T11:00:00Z","type":1}]}"#,
        ))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let rcps = client.get_recipients().await.expect("recipients");
    assert_eq!(rcps.len(), 1);
    assert!(rcps[0].pgp_enabled);

    client
        .create_recipient("backup@example.org")
        .await
        .expect("add rcp");
    client
        .send_recipient_otp("rcp-2")
        .await
        .expect("send rcp otp");
    client
        .activate_recipient("rcp-2", "123456")
        .await
        .expect("activate rcp");
    client
        .update_recipient("rcp-1", &rcps[0].pgp_key, true, true)
        .await
        .expect("update pgp");
    client
        .delete_recipient("rcp-2", "me@proton.me")
        .await
        .expect("delete rcp via PUT");

    let stats = client.get_user_stats().await.expect("user stats");
    assert_eq!(stats.forwards, 142);
    assert_eq!(stats.blocks, 19);
    assert_eq!(stats.aliases, 12);
    assert_eq!(stats.messages.len(), 2);
}

#[tokio::test]
async fn phase3_domains_dns_blocklist_logs_and_settings() {
    use nythe_domain::{AliasFormat, BlocklistType, ListUnsubscribeBehaviour};

    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_p3; Path=/; HttpOnly")
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/domains"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"[{"id":"dom-1","name":"mail.nythe.dev","description":"Personal","recipient":"me@proton.me","from_name":"Nythe","enabled":true,"catch_all":false,"create_alias":true,"owner_verified_at":"2026-12-01T00:00:00Z","mx_verified_at":"2026-12-01T00:00:00Z","send_verified_at":null}]"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/domains/dns-config"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"verify":"mailx-verify=abc123","domain":"mailx.net","dkim_selectors":["s1","s2"],"mx_hosts":["mx1.mailx.net","mx2.mailx.net"]}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/domain"))
        .respond_with(
            ResponseTemplate::new(201).set_body_string(r#"{"id":"dom-2","message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/domain/dom-1"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"updated"}"#))
        .mount(&server)
        .await;

    // Simulate HTTP 400 partial DNS failure returning structured per-record checks
    Mock::given(method("POST"))
        .and(path("/v1/domain/dom-1/verify-dns"))
        .respond_with(ResponseTemplate::new(400).set_body_string(
            r#"{"error":"DKIM missing","checks":[{"name":"TXT","passed":true},{"name":"MX","passed":true},{"name":"DKIM","passed":false,"error":"CNAME not found"}]}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/domain/dom-2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"deleted"}"#))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/blocklist"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"items":[{"id":"bl-1","type":"domain","value":"spam.example","blocked":17}],"total":1}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/blocklist"))
        .respond_with(
            ResponseTemplate::new(201).set_body_string(r#"{"id":"bl-2","message":"added"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/blocklist/bl-1"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"removed"}"#))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/logs"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"[{"id":"log-1","created_at":"2026-12-08T10:00:00Z","log_type":"blocked_sender","from":"promo@spam.example","destination":"shop@mailx.net","message":"Sender blocked","status":"550","remote_mta":"mx.example"}]"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/logs"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"cleared"}"#))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/settings"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"id":"set-1","domain":"mailx.net","recipient":"me@proton.me","from_name":"Alex","alias_format":"words","log_issues":true,"remove_header":false,"list_unsubscribe_behaviour":1,"block_trackers":true}"#,
        ))
        .mount(&server)
        .await;

    for ep in [
        "/v1/settings/domain",
        "/v1/settings/recipient",
        "/v1/settings/alias-format",
        "/v1/settings/from-name",
        "/v1/settings/block-trackers",
        "/v1/settings/remove-header",
        "/v1/settings/log-issues",
        "/v1/settings/list-unsubscribe-behaviour",
    ] {
        Mock::given(method("PUT"))
            .and(path(ep))
            .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
            .mount(&server)
            .await;
    }

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let domains = client.get_domains().await.expect("domains");
    assert_eq!(domains.len(), 1);
    assert_eq!(domains[0].recipient, "me@proton.me");

    let dns_cfg = client.get_dns_config().await.expect("dns config");
    assert_eq!(dns_cfg.mx_hosts.len(), 2);

    client
        .create_domain("Custom.ORG")
        .await
        .expect("create domain");
    client
        .update_domain("dom-1", "Desc", "me@proton.me", "Alex", true, true, true)
        .await
        .expect("update domain");

    let verify = client.verify_domain_dns("dom-1").await.expect("verify dns");
    assert!(!verify.all_passed);
    assert_eq!(verify.checks.len(), 3);
    assert!(!verify.checks[2].passed);

    client.delete_domain("dom-2").await.expect("delete domain");

    let bl = client.get_all_blocklist().await.expect("blocklist");
    assert_eq!(bl.len(), 1);
    assert_eq!(bl[0].blocked, 17);
    client
        .add_blocklist_item(BlocklistType::Domain, "@Ads.Example.COM")
        .await
        .expect("add blocklist");
    client
        .delete_blocklist_item("bl-1")
        .await
        .expect("delete blocklist");

    let logs = client.get_logs().await.expect("logs");
    assert_eq!(logs.len(), 1);
    assert_eq!(logs[0].log_type, "blocked_sender");
    client.delete_all_logs().await.expect("clear logs");

    let settings = client.get_settings().await.expect("settings");
    assert!(settings.block_trackers);
    assert_eq!(settings.list_unsubscribe_behaviour, 1);

    client
        .update_default_domain("mailx.net")
        .await
        .expect("domain");
    client
        .update_default_recipient("me@proton.me")
        .await
        .expect("rcp");
    client
        .update_default_alias_format(AliasFormat::Uuid)
        .await
        .expect("fmt");
    client
        .update_default_from_name("Nythe")
        .await
        .expect("from");
    client.update_block_trackers(true).await.expect("trackers");
    client.update_remove_header(true).await.expect("header");
    client.update_log_issues(false).await.expect("logs");
    client
        .update_list_unsubscribe_behaviour(ListUnsubscribeBehaviour::BlockDomain)
        .await
        .expect("unsub");
}

#[test]
fn production_https_client_constructs_cleanly() {
    let client = MailxClient::new("https://api.mailx.net").expect("prod https client");
    assert_eq!(client.base_url(), "https://api.mailx.net");
}

#[tokio::test]
async fn phase4_rules_access_keys_and_security() {
    use nythe_domain::{RuleAction, RuleCondition, RuleDraft};

    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_p4; Path=/; HttpOnly")
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/rules"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"[{"id":"r-1","name":"Block newsletters","order":0,"operator":"AND","conditions":[{"type":"is_mailing_list","match":"","values":[]}],"actions":[{"type":"block"}],"forwards":true,"replies":false,"sends":false,"active":true,"applied":12}]"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/rule"))
        .respond_with(ResponseTemplate::new(201).set_body_string(
            r#"{"message":"Rule created successfully.","rule":{"id":"r-2","name":"Tag alerts","order":1,"operator":"AND","conditions":[{"type":"subject","match":"contains","values":["alert"]}],"actions":[{"type":"replace_subject","value":"[Alert] {subject}"}],"forwards":true,"replies":false,"sends":false,"active":true,"applied":0}}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/rule/r-2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"message":"Rule updated successfully.","rule":{"id":"r-2","name":"Tag alerts v2","order":1,"operator":"OR","conditions":[{"type":"subject","match":"contains","values":["alert"]}],"actions":[{"type":"replace_subject","value":"[Alert] {subject}"}],"forwards":true,"replies":false,"sends":false,"active":true,"applied":0}}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/rule/r-2/active"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/rules/order"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/rule/r-2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/accesskeys"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"[{"id":"ak-1","name":"Browser Extension","created_at":"2026-12-01T00:00:00Z","expires_at":"2027-12-01T00:00:00Z"}]"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/accesskeys"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"token":"11111111-1111-1111-1111-111111111111.0123456789abcdef0123456789abcdef0123456789abcdef"}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/user/totp/enable"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"secret":"JBSWY3DPEHPK3PXP","account":"user@example.com","uri":"otpauth://totp/Mailx:user@example.com?secret=JBSWY3DPEHPK3PXP"}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/user/totp/enable/confirm"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"backup":"BACKUP1234"}"#))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/user/totp/disable"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/user/changepassword"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/user/stepup/password"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("PUT"))
        .and(path("/v1/user/changeemail"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/user/sendotp"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/user/activate"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    let new_pass = SecretString::new("AnotherStrongPass456!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let rules = client.get_rules().await.expect("rules");
    assert_eq!(rules.len(), 1);
    assert_eq!(rules[0].name, "Block newsletters");

    let draft = RuleDraft {
        name: "Tag alerts".into(),
        operator: "AND".into(),
        conditions: vec![RuleCondition {
            cond_type: "subject".into(),
            match_mode: "contains".into(),
            values: vec!["alert".into()],
        }],
        actions: vec![RuleAction {
            action_type: "replace_subject".into(),
            value: "[Alert] {subject}".into(),
        }],
        forwards: true,
        replies: false,
        sends: false,
    };
    let created = client.create_rule(&draft).await.expect("create rule");
    assert_eq!(created.id, "r-2");
    let updated = client
        .update_rule("r-2", &draft)
        .await
        .expect("update rule");
    assert_eq!(updated.name, "Tag alerts v2");
    client
        .set_rule_active("r-2", false)
        .await
        .expect("toggle active");
    client
        .reorder_rules(&["r-2".into(), "r-1".into()])
        .await
        .expect("reorder");
    client.delete_rule("r-2").await.expect("delete rule");

    let keys = client.get_access_keys().await.expect("keys");
    assert_eq!(keys.len(), 1);
    let created_key = client
        .create_access_key("Android Key", "")
        .await
        .expect("create key");
    assert_eq!(created_key.expose_secret().len(), 85);

    let setup = client.totp_enable().await.expect("totp enable");
    assert_eq!(setup.secret, "JBSWY3DPEHPK3PXP");
    let backup = client
        .totp_enable_confirm("123456")
        .await
        .expect("totp confirm");
    assert_eq!(backup.backup, "BACKUP1234");
    client.totp_disable("123456").await.expect("totp disable");

    client
        .change_password(&pass, &new_pass)
        .await
        .expect("change password");
    client.stepup_password(&new_pass).await.expect("stepup");
    client
        .change_email("new@example.com")
        .await
        .expect("change email");
    client.send_user_otp().await.expect("send user otp");
    client.activate_user("482910").await.expect("activate user");
}

#[tokio::test]
async fn phase5_csv_announcements_logfile_and_updater() {
    use wiremock::matchers::body_string_contains;

    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header(
                    "Set-Cookie",
                    "authn=phase5_cookie; Path=/; HttpOnly; Secure",
                )
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/announcements"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"[
                {"title":"Maintenance","body":"<p>Scheduled <b>upgrade</b> &amp; restart</p>","link":"https://mailx.net/status"},
                {"title":"Phish","body":"<script>alert(1)</script>Check","link":"javascript:alert(1)"}
            ]"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/aliases/export"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Content-Type", "text/csv")
                .set_body_string(
                    "alias,description,enabled,recipients\nshop@mailx.net,=CMD(),true,me@example.com\n",
                ),
        )
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/aliases/import"))
        .and(body_string_contains("name=\"file\"; filename=\"aliases.csv\""))
        .and(body_string_contains("shop@mailx.net"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"message":"Aliases imported with skipped rows.","count":2,"skipped":[{"row":3,"alias":"bad@mailx.net","reason":"Invalid domain"}]}"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/log/file/log-99"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Content-Type", "text/plain")
                .set_body_string("550 5.1.1 User unknown\nRemote-MTA: mx.example.net\n"),
        )
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/update.json"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r####"{
                "latest_version": "0.5.0",
                "tag": "v0.5.0",
                "release_url": "https://github.com/nytharrea/Nythe/releases/tag/v0.5.0",
                "arm64_apk_url": "https://github.com/nytharrea/Nythe/releases/download/v0.5.0/app-arm64-v8a-release.apk",
                "arm64_sha256": "deadbeef",
                "universal_apk_url": "http://insecure.example/app.apk",
                "universal_sha256": "cafebabe",
                "changelog": "### What's New\n- CSV backup & restore"
            }"####,
        ))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");

    // Announcements are public (callable even before login)
    let announcements = client.get_announcements().await.expect("announcements");
    assert_eq!(announcements.len(), 2);
    assert_eq!(announcements[0].body, "Scheduled upgrade & restart");
    assert_eq!(announcements[0].link, "https://mailx.net/status");
    assert!(announcements[1].link.is_empty());

    // Log in with FullWeb session for CSV & log file endpoints
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let exported = client.export_aliases_csv().await.expect("export csv");
    assert!(exported.contains("shop@mailx.net,'=CMD(),true,me@example.com"));

    let import_res = client
        .import_aliases_csv(
            b"alias,description,enabled,recipients\nshop@mailx.net,Shop,true,me@example.com\n",
        )
        .await
        .expect("import csv");
    assert_eq!(import_res.count, 2);
    assert_eq!(import_res.skipped.len(), 1);
    assert_eq!(import_res.skipped[0].row, 3);

    let log_text = client.get_log_file("log-99").await.expect("log file");
    assert!(log_text.contains("550 5.1.1 User unknown"));
    assert!(client.get_log_file("../etc/passwd").await.is_err());

    // Update manifest rejects cleartext HTTP in production entrypoint
    #[cfg(feature = "self-updater")]
    {
        assert_eq!(
            nythe_net::fetch_update_manifest("http://github.com/update.json")
                .await
                .err(),
            Some(MailxApiError::CleartextHttpBlocked)
        );
        let manifest =
            nythe_net::fetch_update_manifest_for_test(&format!("{}/update.json", server.uri()))
                .await
                .expect("manifest");
        assert_eq!(manifest.latest_version, "0.5.0");
        assert_eq!(
            manifest.release_url,
            "https://github.com/nytharrea/Nythe/releases/tag/v0.5.0"
        );
        assert!(manifest.universal_apk_url.is_empty());
    }
}

#[tokio::test]
async fn phase6_wildcard_info_credentials_and_account_deletion() {
    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header(
                    "Set-Cookie",
                    "authn=phase6_cookie; Path=/; HttpOnly; Secure",
                )
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/alias/wildcard-domain-info"))
        .and(query_param("domain", "mailx.net"))
        .respond_with(
            ResponseTemplate::new(200)
                .set_body_string(r#"{"count":1,"limit":2,"delimiters_used":["+"]}"#),
        )
        .mount(&server)
        .await;

    Mock::given(method("GET"))
        .and(path("/v1/user/credentials"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"[{"id":"cred-1","created_at":"2026-12-01T12:00:00Z","user_id":"u1"}]"#,
        ))
        .mount(&server)
        .await;

    Mock::given(method("DELETE"))
        .and(path("/v1/user/credential/cred-1"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/user/delete/request"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"otp":"AB12CD34"}"#))
        .mount(&server)
        .await;

    Mock::given(method("POST"))
        .and(path("/v1/user/delete"))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let wc = client
        .get_wildcard_domain_info("mailx.net")
        .await
        .expect("wildcard info");
    assert_eq!(wc.count, 1);
    assert_eq!(wc.limit, 2);
    assert_eq!(wc.delimiters_used, vec!["+"]);

    let creds = client.get_credentials().await.expect("credentials");
    assert_eq!(creds.len(), 1);
    assert_eq!(creds[0].id, "cred-1");
    client
        .delete_credential("cred-1")
        .await
        .expect("delete credential");
    assert!(client.delete_credential("../bad").await.is_err());

    let otp = client.request_delete_user().await.expect("delete otp");
    assert_eq!(otp, "AB12CD34");
    assert!(client.confirm_delete_user("SHORT").await.is_err());
    client
        .confirm_delete_user(&otp)
        .await
        .expect("confirm delete");
}

#[tokio::test]
async fn preview18_stepup_methods_and_pgp_hash_protection() {
    let server = MockServer::start().await;
    let hash_64 = "a".repeat(64);

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_p18; Path=/; HttpOnly")
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    // 80001 Step-up requiring passkey only
    Mock::given(method("POST"))
        .and(path("/v1/user/delete/request"))
        .respond_with(
            ResponseTemplate::new(403).set_body_string(
                r#"{"code":80001,"error":"step-up required","methods":{"password":false,"passkey":true}}"#,
            ),
        )
        .mount(&server)
        .await;

    // PUT /v1/recipient must send exact 64-char hash verbatim so server does not wipe stored key
    Mock::given(method("PUT"))
        .and(path("/v1/recipient"))
        .and(body_json(serde_json::json!({
            "id": "rcp-pgp",
            "pgp_key": hash_64,
            "pgp_enabled": true,
            "pgp_inline": true
        })))
        .respond_with(ResponseTemplate::new(200).set_body_string(r#"{"message":"ok"}"#))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let stepup_err = client
        .request_delete_user()
        .await
        .expect_err("must return step-up error");
    assert_eq!(
        stepup_err,
        MailxApiError::StepUpRequired {
            password: false,
            passkey: true,
        }
    );
    assert!(stepup_err.to_string().to_lowercase().contains("passkey"));

    client
        .update_recipient("rcp-pgp", &hash_64, true, true)
        .await
        .expect("exact 64-char hash echoed to preserve stored PGP key");
}

#[tokio::test]
async fn preview26_pagination_null_slices_single_alias_and_update_fallback() {
    let server = MockServer::start().await;

    Mock::given(method("POST"))
        .and(path("/v1/login"))
        .respond_with(
            ResponseTemplate::new(200)
                .insert_header("Set-Cookie", "authn=tok_p26; Path=/; HttpOnly")
                .set_body_string(r#"{"message":"ok"}"#),
        )
        .mount(&server)
        .await;

    // 1-based multi-page aliases: page=1 then page=2
    Mock::given(method("GET"))
        .and(path("/v1/aliases"))
        .and(query_param("page", "1"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"aliases":[{"id":"a1","name":"one@mailx.net","enabled":true}],"total":2}"#,
        ))
        .mount(&server)
        .await;
    Mock::given(method("GET"))
        .and(path("/v1/aliases"))
        .and(query_param("page", "2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"aliases":[{"id":"a2","name":"two@mailx.net","enabled":true}],"total":2}"#,
        ))
        .mount(&server)
        .await;

    // 1-based multi-page blocklist: page=1 then page=2
    Mock::given(method("GET"))
        .and(path("/v1/blocklist"))
        .and(query_param("page", "1"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"items":[{"id":"b1","type":"domain","value":"spam1.example","blocked":3}],"total":2}"#,
        ))
        .mount(&server)
        .await;
    Mock::given(method("GET"))
        .and(path("/v1/blocklist"))
        .and(query_param("page", "2"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"items":[{"id":"b2","type":"email","value":"bad@spam2.example","blocked":1}],"total":2}"#,
        ))
        .mount(&server)
        .await;

    // Single alias refresh GET /v1/alias/:id
    Mock::given(method("GET"))
        .and(path("/v1/alias/a1"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"id":"a1","name":"one@mailx.net","enabled":true,"stats":{"forwards":9,"blocks":2}}"#,
        ))
        .mount(&server)
        .await;

    // Top-level JSON null lists (Go nil slices)
    Mock::given(method("GET"))
        .and(path("/v1/announcements"))
        .respond_with(ResponseTemplate::new(200).set_body_string("null"))
        .mount(&server)
        .await;
    Mock::given(method("GET"))
        .and(path("/v1/logs"))
        .respond_with(ResponseTemplate::new(200).set_body_string("null"))
        .mount(&server)
        .await;

    // Update manifest 404 -> GitHub Releases API fallback
    Mock::given(method("GET"))
        .and(path("/missing-update.json"))
        .respond_with(ResponseTemplate::new(404))
        .mount(&server)
        .await;
    Mock::given(method("GET"))
        .and(path("/gh-api/releases/latest"))
        .respond_with(ResponseTemplate::new(200).set_body_string(
            r#"{"tag_name":"v0.2.0","html_url":"https://github.com/nytharrea/Nythe/releases/tag/v0.2.0","published_at":"2026-12-28T10:00:00Z","body":"- Atelier OLED\n- Faster core"}"#,
        ))
        .mount(&server)
        .await;

    let client = MailxClient::new_for_test(&server.uri()).expect("test client");
    let pass = SecretString::new("SuperStrongPass123!");
    client
        .login("user@example.com", &pass, "", true)
        .await
        .expect("login");

    let aliases = client.get_all_aliases().await.expect("paginated aliases");
    assert_eq!(aliases.len(), 2);
    assert_eq!(aliases[0].id, "a1");
    assert_eq!(aliases[1].id, "a2");

    let blocklist = client
        .get_all_blocklist()
        .await
        .expect("paginated blocklist");
    assert_eq!(blocklist.len(), 2);

    let single = client.get_alias("a1").await.expect("single alias");
    assert_eq!(single.stats.forwards, 9);

    assert!(
        client
            .get_parsed_announcements()
            .await
            .expect("null notices")
            .is_empty()
    );
    assert!(client.get_logs().await.expect("null logs").is_empty());

    #[cfg(feature = "self-updater")]
    {
        let fallback = nythe_net::fetch_update_manifest_with_fallback_for_test(
            &format!("{}/missing-update.json", server.uri()),
            &format!("{}/gh-api/releases/latest", server.uri()),
        )
        .await
        .expect("fallback github api");
        assert_eq!(fallback.latest_version, "0.2.0");
        assert_eq!(fallback.tag, "v0.2.0");
        assert_eq!(
            fallback.release_url,
            "https://github.com/nytharrea/Nythe/releases/tag/v0.2.0"
        );
        assert!(fallback.changelog.contains("Atelier OLED"));
    }
}
