use std::collections::{HashMap, HashSet};
use std::sync::Mutex;
use std::time::{Duration, Instant};

/// Distinct Mailx server rate-limit buckets (`routes.go` `limit.New(...)`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum RateLimitBucket {
    /// `POST /v1/login`, `POST /v1/api/authenticate` (5 / 10m)
    Auth,
    /// OTP, password/email/TOTP/delete-account (5 / 10m)
    OtpSecurity,
    /// `POST /v1/aliases/import` (5 / 24h)
    CsvImport,
    /// Standard API endpoints
    General,
}

#[derive(Debug, Default)]
pub struct RateLimitTracker {
    blocked_until: Mutex<HashMap<RateLimitBucket, Instant>>,
}

impl RateLimitTracker {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn record_429(&self, bucket: RateLimitBucket, retry_after_secs: u64) {
        if let Ok(mut map) = self.blocked_until.lock() {
            let until = Instant::now() + Duration::from_secs(retry_after_secs.max(1));
            map.insert(bucket, until);
        }
    }

    pub fn remaining_secs(&self, bucket: RateLimitBucket) -> Option<u64> {
        let mut map = self.blocked_until.lock().ok()?;
        let now = Instant::now();
        if let Some(&until) = map.get(&bucket) {
            if until > now {
                return Some((until - now).as_secs().max(1));
            }
            map.remove(&bucket);
        }
        None
    }
}

/// Prevents accidental double-tap duplicate mutations by tracking in-flight operation keys.
#[derive(Debug, Default)]
pub struct SingleFlightGuard {
    in_flight: Mutex<HashSet<String>>,
}

pub struct FlightPermit<'a> {
    guard: &'a SingleFlightGuard,
    key: String,
}

impl Drop for FlightPermit<'_> {
    fn drop(&mut self) {
        if let Ok(mut set) = self.guard.in_flight.lock() {
            set.remove(&self.key);
        }
    }
}

impl SingleFlightGuard {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn try_acquire(&self, key: impl Into<String>) -> Option<FlightPermit<'_>> {
        let key = key.into();
        let mut set = self.in_flight.lock().ok()?;
        if set.insert(key.clone()) {
            Some(FlightPermit { guard: self, key })
        } else {
            None
        }
    }
}
