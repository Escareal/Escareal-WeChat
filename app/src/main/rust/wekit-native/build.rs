use sha2::{Digest, Sha256};
use std::{
    env, fs,
    path::{Path, PathBuf},
    process::Command,
};

const LIBVPX_VERSION: &str = "1.16.0";
const LIBVPX_ARCHIVE_SHA256: &str =
    "7a479a3c66b9f5d5542a4c6a1b7d3768a983b1e5c14c60a9396edc9b649e015c";

fn main() {
    let target_os = env::var("CARGO_CFG_TARGET_OS").unwrap_or_default();
    if target_os == "android" {
        println!("cargo:rustc-link-lib=log");
        println!("cargo:rustc-link-lib=dl");
        println!("cargo:rustc-link-lib=unwind");
    }

    build_vpx_decoder(&target_os);

    let bindings = bindgen::Builder::default()
        .header("include/native_hook.h")
        .parse_callbacks(Box::new(bindgen::CargoCallbacks::new()))
        .generate()
        .expect("Failed to generate bindings");

    let out_path = PathBuf::from(env::var("OUT_DIR").unwrap());
    bindings
        .write_to_file(out_path.join("bindings.rs"))
        .expect("Failed to write bindings");
}

fn build_vpx_decoder(target_os: &str) {
    println!("cargo:rerun-if-changed=include/wekit_vpx_decoder.c");
    let include_paths = if target_os == "android" {
        vec![build_android_libvpx()]
    } else {
        pkg_config::Config::new()
            .cargo_metadata(false)
            .probe("vpx")
            .expect("libvpx development files are required for host builds")
            .include_paths
    };

    let mut wrapper = cc::Build::new();
    wrapper.file("include/wekit_vpx_decoder.c");
    include_paths.iter().for_each(|path| {
        wrapper.include(path);
    });
    wrapper.compile("wekit_vpx_decoder");

    if target_os == "android" {
        println!("cargo:rustc-link-lib=static=vpx");
        println!("cargo:rustc-link-lib=m");
    } else {
        println!("cargo:rustc-link-lib=vpx");
    }
}

fn build_android_libvpx() -> PathBuf {
    let out_dir = PathBuf::from(env::var_os("OUT_DIR").expect("OUT_DIR is missing"));
    let source = out_dir.join(format!("libvpx-{LIBVPX_VERSION}"));
    let build = out_dir.join("libvpx-build");
    let library = build.join("libvpx.a");

    if !source.join("configure").is_file() {
        let archive = verified_libvpx_archive();
        let tar = env::var_os("WEKITE_TAR").unwrap_or_else(|| "tar".into());
        let status = Command::new(tar)
            .args(["-xzf"])
            .arg(&archive)
            .arg("-C")
            .arg(&out_dir)
            .status()
            .expect("failed to run tar while extracting libvpx");
        assert!(status.success(), "failed to extract libvpx");
    }
    prepare_windows_configure(&source);

    if !library.is_file() {
        let _ = fs::remove_dir_all(&build);
        fs::create_dir_all(&build).expect("failed to create libvpx build directory");
        configure_android_libvpx(&source, &build);
        let jobs = std::thread::available_parallelism()
            .map(usize::from)
            .unwrap_or(2)
            .min(8);
        let temp = build.join("tmp");
        fs::create_dir_all(&temp).expect("failed to create libvpx temp directory");
        let status = Command::new("make")
            .arg(format!("-j{jobs}"))
            .current_dir(&build)
            .env("TMPDIR", temp.to_string_lossy().replace('\\', "/"))
            .env("TMP", temp.to_string_lossy().replace('\\', "/"))
            .env("TEMP", temp.to_string_lossy().replace('\\', "/"))
            .status()
            .expect("failed to run make while building libvpx");
        assert!(
            status.success() && library.is_file(),
            "failed to build libvpx"
        );
    }

    println!("cargo:rustc-link-search=native={}", build.display());
    source
}

fn verified_libvpx_archive() -> PathBuf {
    println!("cargo:rerun-if-env-changed=WEKITE_LIBVPX_ARCHIVE");
    let archive = env::var_os("WEKITE_LIBVPX_ARCHIVE")
        .map(PathBuf::from)
        .expect("provide a local libvpx archive via WEKITE_LIBVPX_ARCHIVE");
    println!("cargo:rerun-if-changed={}", archive.display());
    assert_eq!(
        file_sha256(&archive),
        LIBVPX_ARCHIVE_SHA256,
        "libvpx archive checksum mismatch",
    );
    archive
}

fn configure_android_libvpx(source: &Path, build: &Path) {
    let rust_target = env::var("TARGET").expect("TARGET is missing");
    let (vpx_target, clang_target) = match rust_target.as_str() {
        "aarch64-linux-android" => ("arm64-android-gcc", "aarch64-linux-android28"),
        "armv7-linux-androideabi" => ("armv7-android-gcc", "armv7a-linux-androideabi28"),
        other => panic!("unsupported Android target for libvpx: {other}"),
    };
    let cc = android_cc(target_tool("CC", &rust_target), false);
    let cxx = android_cc(target_tool("CXX", &rust_target), true);
    let ar = windows_exe(&target_tool("AR", &rust_target));
    let toolchain = cc
        .parent()
        .expect("Android compiler has no parent directory");
    let temp = build.join("tmp");
    fs::create_dir_all(&temp).expect("failed to create libvpx temp directory");
    let temp_string = temp.to_string_lossy().replace('\\', "/");
    let mut command = if cfg!(windows) {
        let shell = env::var_os("WEKITE_SH").unwrap_or_else(|| "sh".into());
        let mut command = Command::new(shell);
        command.arg(source.join("configure").to_string_lossy().replace('\\', "/"));
        command
    } else {
        Command::new(source.join("configure"))
    };
    command
        .arg(format!("--target={vpx_target}"))
        .args([
            "--disable-examples",
            "--disable-tools",
            "--disable-docs",
            "--disable-unit-tests",
            "--disable-install-bins",
            "--disable-install-docs",
            "--disable-webm-io",
            "--disable-libyuv",
            "--disable-vp8",
            "--disable-vp9-encoder",
            "--enable-vp9-decoder",
            "--enable-pic",
            "--enable-small",
        ])
        .args(if rust_target == "armv7-linux-androideabi" {
            // The Windows-hosted POSIX build invokes the assembler without -c.
            // Use libvpx's portable C/NEON-intrinsics path for ARM32; ARM64
            // keeps its optimized assembly path.
            vec!["--disable-neon-asm"]
        } else {
            Vec::new()
        })
        .env("CC", &cc)
        .env("CXX", &cxx)
        .env("LD", &cc)
        .env("AR", &ar)
        .env("AS", &cc)
        .env("NM", windows_exe(&toolchain.join("llvm-nm")))
        .env("STRIP", windows_exe(&toolchain.join("llvm-strip")))
        .env("TMPDIR", &temp_string)
        .env("TMP", &temp_string)
        .env("TEMP", &temp_string)
        .current_dir(build);
    if cfg!(windows) {
        command
            .env("CFLAGS", format!("--target={clang_target}"))
            .env("CXXFLAGS", format!("--target={clang_target}"))
            .env("LDFLAGS", format!("--target={clang_target}"))
            .env("ASFLAGS", format!("--target={clang_target}"));
    }
    let status = command.status().expect("failed to configure libvpx");
    assert!(status.success(), "failed to configure libvpx");
}

/// Resolve the raw NDK compiler when Cargo's cross target uses a `.cmd` wrapper.
fn android_cc(path: PathBuf, cxx: bool) -> PathBuf {
    if cfg!(windows) && path.extension().is_some_and(|ext| ext == "cmd") {
        if let Some(parent) = path.parent() {
            let name = if cxx { "clang++.exe" } else { "clang.exe" };
            return parent.join(name);
        }
    }
    windows_exe(&path)
}

fn windows_exe(path: &Path) -> PathBuf {
    if cfg!(windows) && !path.exists() {
        let with_ext = PathBuf::from(format!("{}.exe", path.display()));
        if with_ext.exists() {
            return with_ext;
        }
    }
    path.to_path_buf()
}

/// BusyBox' `diff --version` probe fails even though BusyBox diff otherwise works.
/// The archive is verified before extraction; patch only the throw-away OUT_DIR copy.
fn prepare_windows_configure(source: &Path) {
    if !cfg!(windows) {
        return;
    }
    let path = source.join("configure");
    let text = fs::read_to_string(&path).expect("failed to read libvpx configure");
    let old = "if ! diff --version >/dev/null; then\n  die \"diff missing: Try installing diffutils via your package manager.\"\nfi";
    let new = "if ! command -v diff >/dev/null 2>&1; then\n  die \"diff missing: Try installing diffutils via your package manager.\"\nfi";
    if text.contains(old) {
        fs::write(&path, text.replacen(old, new, 1))
            .expect("failed to patch libvpx configure for BusyBox diff");
    } else if !text.contains("command -v diff") {
        panic!("unexpected libvpx configure diff probe");
    }
}

fn target_tool(prefix: &str, target: &str) -> PathBuf {
    let candidates = [
        format!("{prefix}_{target}"),
        format!("{prefix}_{}", target.replace('-', "_")),
        prefix.to_string(),
    ];
    candidates
        .iter()
        .find_map(env::var_os)
        .map(PathBuf::from)
        .unwrap_or_else(|| panic!("{prefix} is not configured for {target}"))
}

fn file_sha256(path: &Path) -> String {
    let bytes = fs::read(path).expect("failed to read downloaded libvpx archive");
    Sha256::digest(bytes)
        .iter()
        .map(|byte| format!("{byte:02x}"))
        .collect()
}
