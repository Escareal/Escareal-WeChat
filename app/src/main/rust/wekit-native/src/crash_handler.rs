//! Native crash handler
//!
//! Design constraints:
//! - Inside the signal handler, only async-signal-safe primitives are used:
//!   raw `write()` / `open()` / `close()` / `read()` syscalls and the
//!   bespoke [`Writer`] that formats numbers without heap allocation.
//! - Outside the signal handler (install / uninstall / trigger paths),
//!   `format!` is fine because we are in a normal call context.

use core::{mem::MaybeUninit, sync::atomic::Ordering};
use libc::*;

use crate::{
    crash_triggerer::{HANDLER_INSTALLED, IS_HANDLING_CRASH},
    loge, logi,
};

// ─────────────────────────────────────────────────────────────────────────────
// Constants
// ─────────────────────────────────────────────────────────────────────────────

const SIGNALS: &[c_int] = &[SIGSEGV, SIGABRT, SIGFPE, SIGILL, SIGBUS, SIGTRAP];
const MAX_SIGNALS: usize = 32;

static mut G_CRASH_LOG_DIR: [u8; 512] = [0u8; 512];
/// Crash-log file-name prefix, handed over by `CrashLogsManager` at install time so both
/// writers agree on one naming scheme. Null-terminated.
static mut G_CRASH_LOG_NAME_PREFIX: [u8; 64] = [0u8; 64];
static mut G_OLD_HANDLERS: [MaybeUninit<sigaction>; MAX_SIGNALS] =
    [MaybeUninit::uninit(); MAX_SIGNALS];

// ─────────────────────────────────────────────────────────────────────────────
// Signal name / description helpers
// ─────────────────────────────────────────────────────────────────────────────

fn signal_name(sig: c_int) -> &'static str {
    match sig {
        SIGSEGV => "SIGSEGV",
        SIGABRT => "SIGABRT",
        SIGFPE => "SIGFPE",
        SIGILL => "SIGILL",
        SIGBUS => "SIGBUS",
        SIGTRAP => "SIGTRAP",
        _ => "UNKNOWN",
    }
}

struct Writer {
    fd: c_int,
}

impl Writer {
    fn new(fd: c_int) -> Self {
        Self { fd }
    }

    fn bytes(&self, data: &[u8]) {
        let mut ptr = data.as_ptr();
        let mut rem = data.len();
        while rem > 0 {
            let n = unsafe { write(self.fd, ptr as *const c_void, rem) };
            if n <= 0 {
                break;
            }
            unsafe {
                ptr = ptr.add(n as usize);
            }
            rem -= n as usize;
        }
    }

    fn s(&self, s: &str) {
        self.bytes(s.as_bytes());
    }

    fn sep(&self, title: &str) {
        self.s("========================================\n");
        self.s(title);
        self.s("\n========================================\n");
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Helper: write a decimal u64 zero-padded to `width` into a raw byte slice.
// Returns the number of bytes written.  Used only for filename/timestamp
// building inside the signal handler where format! is avoided.
// ─────────────────────────────────────────────────────────────────────────────

fn write_padded_u64(buf: &mut [u8], mut n: u64, width: usize) -> usize {
    let mut tmp = [b'0'; 20];
    let mut i = 20usize;
    if n == 0 {
        tmp[19] = b'0';
        i = 19;
    } else {
        while n > 0 {
            i -= 1;
            tmp[i] = b'0' + (n % 10) as u8;
            n /= 10;
        }
    }
    let digits = &tmp[i..];
    let pad = width.saturating_sub(digits.len());
    let total = pad + digits.len();
    buf[..pad].fill(b'0');
    buf[pad..total].copy_from_slice(digits);
    total
}

// ─────────────────────────────────────────────────────────────────────────────
// Crash log writer — called from the signal handler
// ─────────────────────────────────────────────────────────────────────────────

/// # Safety
/// Must only be called from a signal handler.  `info` and `ctx` are the
/// pointers delivered by the kernel; both may be null.
unsafe fn write_crash_log(sig: c_int) {
    unsafe {
        // ── Build the log filename without any heap allocation ───────────────────
        // Must stay byte-compatible with the Java-side naming in `CrashLogsManager`:
        // "<prefix>yyyy-MM-dd_HH-mm-ss-SSS.log". `allCrashLogs` filters on that prefix
        // and suffix, so a report named any other way never surfaces in the logs UI.
        let mut wall: timespec = core::mem::zeroed();
        clock_gettime(CLOCK_REALTIME, &mut wall);
        let now: time_t = wall.tv_sec as time_t;
        let millis = (wall.tv_nsec / 1_000_000) as u64;
        let mut tm_buf: tm = core::mem::zeroed();
        localtime_r(&now, &mut tm_buf);

        let dir_len = (&raw const G_CRASH_LOG_DIR)
            .as_ref()
            .unwrap()
            .iter()
            .position(|&b| b == 0)
            .unwrap_or(0);
        let dir = &G_CRASH_LOG_DIR[..dir_len];

        let prefix_len = (&raw const G_CRASH_LOG_NAME_PREFIX)
            .as_ref()
            .unwrap()
            .iter()
            .position(|&b| b == 0)
            .unwrap_or(0);
        let prefix = &G_CRASH_LOG_NAME_PREFIX[..prefix_len];

        let mut fname = [0u8; 640];
        // dir + '/' + prefix + 23-byte timestamp + ".log" + NUL
        if dir_len + 1 + prefix_len + 23 + 4 + 1 > fname.len() {
            return;
        }
        let mut p = 0usize;

        fname[p..p + dir_len].copy_from_slice(dir);
        p += dir_len;
        fname[p] = b'/';
        p += 1;
        fname[p..p + prefix_len].copy_from_slice(prefix);
        p += prefix_len;
        p += write_padded_u64(&mut fname[p..], (tm_buf.tm_year + 1900) as u64, 4);
        fname[p] = b'-';
        p += 1;
        p += write_padded_u64(&mut fname[p..], (tm_buf.tm_mon + 1) as u64, 2);
        fname[p] = b'-';
        p += 1;
        p += write_padded_u64(&mut fname[p..], tm_buf.tm_mday as u64, 2);
        fname[p] = b'_';
        p += 1;
        p += write_padded_u64(&mut fname[p..], tm_buf.tm_hour as u64, 2);
        fname[p] = b'-';
        p += 1;
        p += write_padded_u64(&mut fname[p..], tm_buf.tm_min as u64, 2);
        fname[p] = b'-';
        p += 1;
        p += write_padded_u64(&mut fname[p..], tm_buf.tm_sec as u64, 2);
        fname[p] = b'-';
        p += 1;
        p += write_padded_u64(&mut fname[p..], millis, 3);
        let sfx = b".log";
        fname[p..p + sfx.len()].copy_from_slice(sfx);
        p += sfx.len();
        fname[p] = 0; // null-terminate

        // ── Open log file ────────────────────────────────────────────────────────
        let fd = open(
            fname.as_ptr() as *const c_char,
            O_WRONLY | O_CREAT | O_TRUNC,
            0o600u32,
        );
        if fd < 0 {
            return;
        }

        let w = Writer::new(fd);

        // ── Header ───────────────────────────────────────────────────────────────
        w.s("========================================\n");
        w.s("WeKite Native Crash Report\n");
        w.s("========================================\n\n");
        w.s("Crash Time: ");
        // YYYY-MM-DD HH:MM:SS
        {
            let mut ts = [0u8; 32];
            let mut tp = 0usize;
            tp += write_padded_u64(&mut ts[tp..], (tm_buf.tm_year + 1900) as u64, 4);
            ts[tp] = b'-';
            tp += 1;
            tp += write_padded_u64(&mut ts[tp..], (tm_buf.tm_mon + 1) as u64, 2);
            ts[tp] = b'-';
            tp += 1;
            tp += write_padded_u64(&mut ts[tp..], tm_buf.tm_mday as u64, 2);
            ts[tp] = b' ';
            tp += 1;
            tp += write_padded_u64(&mut ts[tp..], tm_buf.tm_hour as u64, 2);
            ts[tp] = b':';
            tp += 1;
            tp += write_padded_u64(&mut ts[tp..], tm_buf.tm_min as u64, 2);
            ts[tp] = b':';
            tp += 1;
            tp += write_padded_u64(&mut ts[tp..], tm_buf.tm_sec as u64, 2);
            w.bytes(&ts[..tp]);
        }
        w.s("\nCrash Type: NATIVE\n\n");

        w.s("Signal: ");
        w.s(signal_name(sig));
        w.s("\n");

        // ── Footer ────────────────────────────────────────────────────────────────
        w.s("\n");
        w.sep("End of Crash Report");
        close(fd);

        // ── Pending-crash flag file ───────────────────────────────────────────────
        let mut flag_path = [0u8; 560];
        let mut fp = 0usize;
        flag_path[fp..fp + dir_len].copy_from_slice(dir);
        fp += dir_len;
        let flag_name = b"/pending_crash.flag\0";
        flag_path[fp..fp + flag_name.len()].copy_from_slice(flag_name);

        let flag_fd = open(
            flag_path.as_ptr() as *const c_char,
            O_WRONLY | O_CREAT | O_TRUNC,
            0o600u32,
        );
        if flag_fd >= 0 {
            // Write the bare log filename (skip the directory prefix + '/')
            if let Some(slash) = fname[..p].iter().rposition(|&b| b == b'/') {
                let fw = Writer::new(flag_fd);
                fw.bytes(&fname[slash + 1..p]);
            }
            close(flag_fd);
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Signal handler
// ─────────────────────────────────────────────────────────────────────────────

unsafe extern "C" fn signal_handler(sig: c_int, info: *mut siginfo_t, ctx: *mut c_void) {
    unsafe {
        // Guard against recursive crashes
        if IS_HANDLING_CRASH.swap(true, Ordering::SeqCst) {
            _exit(1);
        }

        write_crash_log(sig);

        // ── Invoke the previously-registered handler ──────────────────────────────
        let old = G_OLD_HANDLERS[sig as usize].assume_init_ref();
        if old.sa_flags & SA_SIGINFO != 0 {
            // The old handler wants the full siginfo calling convention.
            // sa_sigaction is stored as a sighandler_t (fn(c_int)); we reinterpret
            // it as the SA_SIGINFO variant via transmute — same as the C++ original.
            let h: unsafe extern "C" fn(c_int, *mut siginfo_t, *mut c_void) =
                core::mem::transmute(old.sa_sigaction);
            h(sig, info, ctx);
        } else if old.sa_sigaction != SIG_DFL as sighandler_t
            && old.sa_sigaction != SIG_IGN as sighandler_t
        {
            // Plain signal(2)-style handler.
            let h: unsafe extern "C" fn(c_int) = core::mem::transmute(old.sa_sigaction);
            h(sig);
        }

        // Restore the default disposition and re-raise to produce the correct
        // termination status / core dump. Do not call the logging macro here:
        // it is not async-signal-safe and can deadlock inside the handler.
        signal(sig, SIG_DFL);
        raise(sig);
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Public API
// ─────────────────────────────────────────────────────────────────────────────

/// Install the native crash handler.  Thread-safe via atomic flag.
///
/// `log_file_name_prefix` comes from `CrashLogsManager` so the reports this handler writes
/// carry the same file names as the Java-side ones.
///
/// Returns `true` on success.
pub fn install_crash_handler(log_dir: &str, log_file_name_prefix: &str) -> bool {
    if HANDLER_INSTALLED.load(Ordering::SeqCst) {
        logi!("native crash handler already installed");
        return true;
    }

    let bytes = log_dir.as_bytes();
    if bytes.is_empty() {
        loge!("invalid crash log directory");
        return false;
    }

    let prefix_bytes = log_file_name_prefix.as_bytes();
    if prefix_bytes.is_empty() {
        loge!("invalid crash log file name prefix");
        return false;
    }

    // Store the directory path globally (null-terminated).
    unsafe {
        let len = bytes
            .len()
            .min((&raw const G_CRASH_LOG_DIR).as_ref().unwrap().len() - 1);
        G_CRASH_LOG_DIR[..len].copy_from_slice(&bytes[..len]);
        G_CRASH_LOG_DIR[len] = 0;
        // Ensure the directory exists.
        mkdir((&raw const G_CRASH_LOG_DIR) as *const c_char, 0o755);
    }

    // Same for the file-name prefix (null-terminated).
    unsafe {
        let len = prefix_bytes
            .len()
            .min((&raw const G_CRASH_LOG_NAME_PREFIX).as_ref().unwrap().len() - 1);
        G_CRASH_LOG_NAME_PREFIX[..len].copy_from_slice(&prefix_bytes[..len]);
        G_CRASH_LOG_NAME_PREFIX[len] = 0;
    }

    // Build the new sigaction — SA_SIGINFO so we receive siginfo_t + ucontext_t.
    let mut sa: sigaction = unsafe { core::mem::zeroed() };
    unsafe { sigemptyset(&mut sa.sa_mask) };
    sa.sa_flags = SA_SIGINFO | SA_ONSTACK;
    sa.sa_sigaction = signal_handler as *const () as sighandler_t;

    let mut all_ok = true;
    for &sig in SIGNALS {
        let slot = sig as usize;
        let ok = unsafe { sigaction(sig, &sa, G_OLD_HANDLERS[slot].as_mut_ptr()) == 0 };
        if ok {
            logi!(
                "installed handler for signal {} ({})",
                sig,
                signal_name(sig)
            );
        } else {
            loge!(
                "failed to install handler for signal {} ({})",
                sig,
                signal_name(sig)
            );
            all_ok = false;
        }
    }

    if all_ok {
        HANDLER_INSTALLED.store(true, Ordering::SeqCst);
        logi!("native crash handler installed successfully");
    }

    all_ok
}

/// Remove the crash handler and restore the original signal dispositions.
pub fn uninstall_crash_handler() {
    if !HANDLER_INSTALLED.load(Ordering::SeqCst) {
        return;
    }
    for &sig in SIGNALS {
        unsafe {
            sigaction(
                sig,
                G_OLD_HANDLERS[sig as usize].as_ptr(),
                core::ptr::null_mut(),
            );
        }
    }
    HANDLER_INSTALLED.store(false, Ordering::SeqCst);
    logi!("Native crash handler uninstalled");
}
