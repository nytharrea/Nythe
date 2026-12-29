use super::*;

impl NytheEngine {
    pub(super) async fn handle_refresh_rules(&self) {
        let _permit = match self.single_flight.try_acquire("refresh_rules") {
            Some(p) => p,
            None => return,
        };
        let Some(client) = self.active_client() else {
            return;
        };
        if client.current_scope() != SessionScope::FullWeb {
            return;
        }
        self.mutate_and_notify(|c| {
            c.snapshot.is_refreshing = true;
        });
        let res = client.get_rules().await;
        match res {
            Ok(rules) => {
                let _ = self.vault.save_rules(&rules);
                self.mutate_and_notify(|c| {
                    c.all_rules = rules;
                    c.rules_loaded = true;
                    c.snapshot.is_refreshing = false;
                    recompute_rules(c);
                });
            }
            Err(e) => {
                self.mutate_and_notify(|c| {
                    c.snapshot.is_refreshing = false;
                });
                self.push_snack(e.to_string(), true);
            }
        }
    }

    pub(super) async fn handle_create_rule(&self, draft: RuleDraft) {
        let existing_count = self.core.read().map(|c| c.all_rules.len()).unwrap_or(0);
        if let Err(e) = validate_rule_limits(&draft, existing_count) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.create_rule(&draft).await;
        self.set_busy(false);
        match res {
            Ok(created) => {
                self.mutate_and_notify(|c| {
                    c.all_rules.push(created);
                    recompute_rules(c);
                });
                self.persist_rules_snapshot();
                self.push_snack("Rule created".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_update_rule(&self, rule_id: &str, draft: RuleDraft) {
        if let Err(e) = validate_rule_limits(&draft, 0) {
            self.push_snack(e.to_string(), true);
            return;
        }
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.update_rule(rule_id, &draft).await;
        self.set_busy(false);
        match res {
            Ok(updated) => {
                self.mutate_and_notify(|c| {
                    if let Some(slot) = c.all_rules.iter_mut().find(|r| r.id == updated.id) {
                        *slot = updated;
                    }
                    recompute_rules(c);
                });
                self.persist_rules_snapshot();
                self.push_snack("Rule updated".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_toggle_rule_active(&self, rule_id: &str, active: bool) {
        let Some(client) = self.active_client() else {
            return;
        };
        match client.set_rule_active(rule_id, active).await {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    if let Some(r) = c.all_rules.iter_mut().find(|r| r.id == rule_id) {
                        r.active = active;
                    }
                    recompute_rules(c);
                });
                self.persist_rules_snapshot();
                self.push_snack(
                    if active {
                        "Rule enabled".into()
                    } else {
                        "Rule paused".into()
                    },
                    false,
                );
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_move_rule(&self, rule_id: &str, move_up: bool) {
        let Some(client) = self.active_client() else {
            return;
        };
        let new_order: Option<Vec<String>> = self.core.read().ok().and_then(|c| {
            let mut ordered: Vec<&Rule> = c.all_rules.iter().collect();
            ordered.sort_by_key(|r| r.order);
            let idx = ordered.iter().position(|r| r.id == rule_id)?;
            let target = if move_up {
                idx.checked_sub(1)?
            } else if idx + 1 < ordered.len() {
                idx + 1
            } else {
                return None;
            };
            let mut ids: Vec<String> = ordered.iter().map(|r| r.id.clone()).collect();
            ids.swap(idx, target);
            Some(ids)
        });
        let Some(ids) = new_order else {
            return;
        };
        match client.reorder_rules(&ids).await {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    for (pos, id) in ids.iter().enumerate() {
                        if let Some(r) = c.all_rules.iter_mut().find(|r| &r.id == id) {
                            r.order = pos as i32;
                        }
                    }
                    recompute_rules(c);
                });
                self.persist_rules_snapshot();
                self.push_snack("Rule order saved".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) async fn handle_delete_rule(&self, rule_id: &str) {
        let Some(client) = self.active_client() else {
            return;
        };
        self.set_busy(true);
        let res = client.delete_rule(rule_id).await;
        self.set_busy(false);
        match res {
            Ok(()) => {
                self.mutate_and_notify(|c| {
                    c.all_rules.retain(|r| r.id != rule_id);
                    recompute_rules(c);
                });
                self.persist_rules_snapshot();
                self.push_snack("Rule deleted".into(), false);
            }
            Err(e) => self.push_snack(e.to_string(), true),
        }
    }

    pub(super) fn handle_run_rule_dry_run(&self, input: &RuleDryRunInput) {
        self.mutate_and_notify(|c| {
            let matches = evaluate_rules_dry_run(&c.all_rules, input);
            c.snapshot.rule_dry_run_results = matches
                .into_iter()
                .map(|m| RuleDryRunMatchSnapshot {
                    rule_id: m.rule_id,
                    rule_name: m.rule_name,
                    matched: m.matched,
                    stopped_processing: m.stopped_processing,
                    actions_summary: m.actions_summary,
                })
                .collect();
        });
    }

    pub(super) fn persist_rules_snapshot(&self) {
        if let Ok(c) = self.core.read() {
            let _ = self.vault.save_rules(&c.all_rules);
        }
    }
}
