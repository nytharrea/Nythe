#![forbid(unsafe_code)]
#![deny(clippy::unwrap_used, clippy::expect_used)]

pub mod client;
pub mod endpoints;
pub mod error;
pub mod rate_limit;

#[cfg(feature = "self-updater")]
pub use client::fetch_update_manifest;
pub use client::{AccessKeyAuthResponse, AuthSession, LoginOutcome, MailxClient, SessionScope};
#[cfg(all(feature = "self-updater", any(test, feature = "test-http")))]
pub use client::{fetch_update_manifest_for_test, fetch_update_manifest_with_fallback_for_test};
pub use endpoints::{ALL_ROUTES, EndpointScope, RouteSpec, find_route};
pub use error::MailxApiError;
pub use rate_limit::{RateLimitBucket, RateLimitTracker, SingleFlightGuard};
