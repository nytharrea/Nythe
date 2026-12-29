#![forbid(unsafe_code)]

fn main() -> std::process::ExitCode {
    if let Err(err) = uniffi_bindgen_kotlin_jni::main() {
        eprintln!("nythe-bindgen failed: {err:#}");
        return std::process::ExitCode::FAILURE;
    }
    std::process::ExitCode::SUCCESS
}
