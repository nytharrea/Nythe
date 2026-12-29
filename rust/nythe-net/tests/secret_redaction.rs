use nythe_domain::{SecretBytes, SecretString};
use nythe_net::AuthSession;

#[test]
fn auth_session_never_leaks_cookie_or_bearer_in_debug() {
    let cookie_secret = "authn_super_secret_token_999111";
    let temp_secret = "authntemp_ram_only_token_777333";
    let bearer_secret = "bearer_api_session_token_555888";

    let full = AuthSession::FullWeb {
        authn_cookie: SecretString::new(cookie_secret),
        authntemp_ram_only: Some(SecretString::new(temp_secret)),
    };
    let api = AuthSession::AccessKeyApi {
        bearer_token: SecretString::new(bearer_secret),
    };

    let full_dbg = format!("{full:?}");
    let api_dbg = format!("{api:?}");

    assert!(!full_dbg.contains(cookie_secret));
    assert!(!full_dbg.contains(temp_secret));
    assert!(!api_dbg.contains(bearer_secret));
    assert!(full_dbg.contains("[REDACTED]"));
    assert!(api_dbg.contains("[REDACTED]"));
}

#[test]
fn dek_secret_bytes_never_leaks_in_debug_or_display() {
    let dek = SecretBytes::new(vec![0x42; 32]);
    let dbg = format!("{dek:?}");
    let disp = format!("{dek}");
    assert!(!dbg.contains("66"));
    assert!(!dbg.contains("42"));
    assert_eq!(disp, "[REDACTED_BYTES]");
}
