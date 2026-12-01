// Zygisk root companion answers local injection allow-list queries.

#![allow(clippy::unnecessary_cast)]

use crate::protocol::*;
use crate::{loge, logw};
use libc::c_int;
use std::fs;

const TARGETS_PATH: &str = "/data/adb/escareal_wechat/injection-targets.tsv";
const APP_USER_RANGE: i32 = 100_000;

// ── Allow-list ────────────────────────────────────────────────────────────────

fn is_enabled_target(uid: i32, process_name: &str) -> bool {
    let content = match fs::read_to_string(TARGETS_PATH) {
        Ok(s) => s,
        Err(_) => return false,
    };
    is_enabled_target_in(&content, uid, process_name)
}

fn is_enabled_target_in(content: &str, uid: i32, process_name: &str) -> bool {
    let user_id = uid / APP_USER_RANGE;
    for line in content.lines() {
        if line.starts_with('#') || line.is_empty() {
            continue;
        }
        let parts: Vec<&str> = line.splitn(4, '\t').collect();
        if parts.len() != 3 {
            continue;
        }
        let (row_user, pkg, enabled) = (parts[0], parts[1], parts[2]);
        if enabled != "1" {
            continue;
        }
        if pkg != "com.tencent.mm" {
            continue;
        }
        let row_uid: i32 = match row_user.parse() {
            Ok(v) => v,
            Err(_) => continue,
        };
        if row_uid != user_id {
            continue;
        }
        if process_name == pkg || process_name.starts_with(&format!("{pkg}:")) {
            return true;
        }
    }
    false
}

struct RequestHeader {
    request_type: u8,
    uid: i32,
    process_name: String,
}

fn read_header(sock: c_int) -> Option<RequestHeader> {
    let request_type = read_u8_from_fd(sock).ok()?;
    let uid = read_i32_from_fd(sock).ok()?;
    let process_name = read_string_from_fd(sock).ok()?;
    Some(RequestHeader {
        request_type,
        uid,
        process_name,
    })
}

/// Called from zygisk_companion_entry in lib.rs.
pub fn handle(sock: c_int) {
    let header = match read_header(sock) {
        Some(h) => h,
        None => {
            loge!("Zygisk: companion: failed to read request identity");
            return;
        }
    };
    let enabled = is_enabled_target(header.uid, &header.process_name);
    if header.request_type == COMPANION_REQUEST_ENABLED {
        let status = if enabled {
            COMPANION_ENABLED
        } else {
            COMPANION_DISABLED
        };
        if write_u8_to_fd(sock, status).is_err() {
            logw!("Zygisk: companion: failed to return target status");
        }
    }
}

#[cfg(test)]
mod tests {
    use super::is_enabled_target_in;

    #[test]
    fn empty_allow_list_is_disabled() {
        assert!(!is_enabled_target_in("", 10_123, "com.tencent.mm"));
    }

    #[test]
    fn default_zero_row_is_disabled() {
        let rows = "# WeKit Zygisk injection targets v1\n0\tcom.tencent.mm\t0\n";
        assert!(!is_enabled_target_in(rows, 10_123, "com.tencent.mm"));
    }

    #[test]
    fn explicitly_enabled_primary_and_child_process_are_allowed() {
        let rows = "0\tcom.tencent.mm\t1\n";
        assert!(is_enabled_target_in(rows, 10_123, "com.tencent.mm"));
        assert!(is_enabled_target_in(rows, 10_123, "com.tencent.mm:push"));
    }

    #[test]
    fn lookalike_package_and_other_user_are_rejected() {
        let rows = "0\tcom.tencent.mm\t1\n";
        assert!(!is_enabled_target_in(rows, 10_123, "com.tencent.mm.evil"));
        assert!(!is_enabled_target_in(rows, 110_123, "com.tencent.mm"));
    }
}
