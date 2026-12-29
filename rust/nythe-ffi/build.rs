fn main() {
    uniffi_bindgen_kotlin_jni::generate_scaffolding();
    println!("cargo:rerun-if-changed=nythe_ffi.lds");
    if std::env::var("CARGO_CFG_TARGET_OS").as_deref() == Ok("android")
        && let Ok(manifest_dir) = std::env::var("CARGO_MANIFEST_DIR")
    {
        let script = std::path::Path::new(&manifest_dir).join("nythe_ffi.lds");
        println!(
            "cargo:rustc-cdylib-link-arg=-Wl,--version-script={}",
            script.display()
        );
    }
}
