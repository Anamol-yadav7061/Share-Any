// SHARE ANY Desktop Core (Windows 10/11, macOS Apple Silicon/Intel, Linux)
// Implements Shared Transfer Protocol v1 streaming SHA-256 and secure token utilities.
use sha2::{Digest, Sha256};
use std::fs::File;
use std::io::{BufReader, Read};

#[tauri::command]
fn compute_file_sha256(path: String) -> Result<String, String> {
    let file = File::open(&path).map_err(|e| format!("Failed to open file: {e}"))?;
    let mut reader = BufReader::new(file);
    let mut hasher = Sha256::new();
    let mut buf = [0u8; 64 * 1024]; // 64 KB fixed streaming buffer
    loop {
        let n = reader.read(&mut buf).map_err(|e| format!("Read error: {e}"))?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hex::encode(hasher.finalize()))
}

#[tauri::command]
fn get_platform_info() -> String {
    format!("SHARE ANY Desktop ({})", std::env::consts::OS)
}

fn main() {
    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![compute_file_sha256, get_platform_info])
        .run(tauri::generate_context!())
        .expect("error while running SHARE ANY desktop");
}
