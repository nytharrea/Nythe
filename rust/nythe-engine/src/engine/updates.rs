use super::*;

impl NytheEngine {
    pub(super) async fn handle_refresh_announcements(&self, silent: bool) {
        let _permit = match self.single_flight.try_acquire("refresh_announcements") {
            Some(p) => p,
            None => return,
        };
        let client = match self.active_client() {
            Some(c) => c,
            None => {
                let server_url = self
                    .core
                    .read()
                    .map(|c| c.snapshot.server_url.clone())
                    .unwrap_or_else(|_| DEFAULT_MAILX_API_URL.to_string());
                match MailxClient::new(&server_url) {
                    Ok(c) => Arc::new(c),
                    Err(_) => return,
                }
            }
        };
        if !silent {
            self.mutate_and_notify(|c| {
                c.snapshot.is_refreshing = true;
            });
        }
        let res = client.get_parsed_announcements().await;
        match res {
            Ok(list) => {
                let count = list.len();
                self.mutate_and_notify(|c| {
                    c.all_notices = list;
                    recompute_announcements(c);
                    if !silent {
                        c.snapshot.is_refreshing = false;
                    }
                });
                if !silent {
                    let msg = if count == 0 {
                        "No active Mailx service notices".to_string()
                    } else if count == 1 {
                        "Loaded 1 service notice".to_string()
                    } else {
                        format!("Loaded {count} service notices")
                    };
                    self.push_snack(msg, false);
                }
            }
            Err(e) => {
                if !silent {
                    self.mutate_and_notify(|c| {
                        c.snapshot.is_refreshing = false;
                    });
                    self.push_snack(e.to_string(), true);
                }
            }
        }
    }

    pub(super) fn handle_mark_notice_read(&self, notice_id: &str) {
        let clean = notice_id.trim();
        if clean.is_empty() {
            return;
        }
        let mut to_save: Option<Vec<String>> = None;
        self.mutate_and_notify(|c| {
            if c.read_notice_ids.insert(clean.to_string()) {
                recompute_announcements(c);
                to_save = Some(c.read_notice_ids.iter().cloned().collect());
            }
        });
        if let Some(ids) = to_save {
            let _ = self.vault.save_read_notice_ids(&ids);
        }
    }

    pub(super) fn handle_mark_all_notices_read(&self) {
        let mut to_save: Option<Vec<String>> = None;
        self.mutate_and_notify(|c| {
            let mut changed = false;
            for n in &c.all_notices {
                if c.read_notice_ids.insert(n.id.clone()) {
                    changed = true;
                }
            }
            if changed {
                recompute_announcements(c);
                to_save = Some(c.read_notice_ids.iter().cloned().collect());
            }
        });
        if let Some(ids) = to_save {
            let _ = self.vault.save_read_notice_ids(&ids);
        }
    }

    #[cfg(feature = "self-updater")]
    pub(super) async fn handle_check_app_update(&self, manifest_url: &str, current_version: &str) {
        let _permit = match self.single_flight.try_acquire("check_app_update") {
            Some(p) => p,
            None => return,
        };
        let cur = current_version.trim().to_string();
        if manifest_url.trim().is_empty() {
            self.mutate_and_notify(|c| {
                c.snapshot.update_check = Some(UpdateCheckSnapshot {
                    is_checking: false,
                    is_update_available: false,
                    current_version: cur.clone(),
                    latest_version: String::new(),
                    tag: String::new(),
                    release_url: String::new(),
                    published_at: String::new(),
                    changelog: String::new(),
                    error_message: "Update checks are disabled in this build".into(),
                });
            });
            return;
        }

        // Open sheet immediately in calm Checking state (fixes Preview 25 silent wait bug)
        self.mutate_and_notify(|c| {
            c.snapshot.update_check = Some(UpdateCheckSnapshot {
                is_checking: true,
                is_update_available: false,
                current_version: cur.clone(),
                latest_version: String::new(),
                tag: String::new(),
                release_url: String::new(),
                published_at: String::new(),
                changelog: String::new(),
                error_message: String::new(),
            });
        });

        let res = fetch_update_manifest(manifest_url).await;
        match res {
            Ok(manifest) => {
                let available = is_newer_semver(&cur, &manifest.latest_version);
                let snap = UpdateCheckSnapshot {
                    is_checking: false,
                    is_update_available: available,
                    current_version: cur,
                    latest_version: manifest.latest_version,
                    tag: manifest.tag,
                    release_url: manifest.release_url,
                    published_at: manifest.published_at,
                    changelog: manifest.changelog,
                    error_message: String::new(),
                };
                self.mutate_and_notify(|c| {
                    c.snapshot.update_check = Some(snap);
                });
            }
            Err(e) => {
                let err_text = match e {
                    MailxApiError::ServerError { status: 404 } => {
                        "No public GitHub release has been published yet.".to_string()
                    }
                    MailxApiError::ValidationError(ref msg)
                        if msg.to_ascii_lowercase().contains("not found") =>
                    {
                        "No public GitHub release has been published yet.".to_string()
                    }
                    other => other.to_string(),
                };
                self.mutate_and_notify(|c| {
                    c.snapshot.update_check = Some(UpdateCheckSnapshot {
                        is_checking: false,
                        is_update_available: false,
                        current_version: cur,
                        latest_version: String::new(),
                        tag: String::new(),
                        release_url: String::new(),
                        published_at: String::new(),
                        changelog: String::new(),
                        error_message: err_text,
                    });
                });
            }
        }
    }

    #[cfg(not(feature = "self-updater"))]
    pub(super) async fn handle_check_app_update(&self, _manifest_url: &str, current_version: &str) {
        self.mutate_and_notify(|c| {
            c.snapshot.update_check = Some(UpdateCheckSnapshot {
                is_checking: false,
                is_update_available: false,
                current_version: current_version.trim().to_string(),
                latest_version: String::new(),
                tag: String::new(),
                release_url: String::new(),
                published_at: String::new(),
                changelog: String::new(),
                error_message: "Update checks are disabled in this build".into(),
            });
        });
    }
}
