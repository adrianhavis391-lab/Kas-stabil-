# Panduan Rilis Otomatis APK Android (GitHub Actions)

Dokumen ini menjelaskan cara kerja otomatisasi build dan publikasi **APK Android** untuk **Kas Stabil** melalui GitHub Actions & GitHub Releases.

---

## 1. Cara Kerja Otomatisasi Release

Workflow berada di [`.github/workflows/android-release.yml`](../.github/workflows/android-release.yml) dan berjalan otomatis setiap kali:

- Ada `push` ke branch **`main`**.
- Dijalankan manual melalui tab **Actions** (`workflow_dispatch`).

Tahapan yang dijalankan secara otomatis:

1. Menyiapkan **JDK 21 (Temurin)**, **Android SDK (API 37.0 & Build Tools 37.0.0)**, dan cache **Gradle**.
2. Membaca `versionName` langsung dari `app/build.gradle.kts`, lalu membentuk **tag unik** berformat:
   ```text
   v<versionName>-build.<github.run_number>
   ```
   Contoh: `v1.1-build.15` (setiap push menghasilkan tag unik dan tidak menimpa rilis sebelumnya).
3. Menjalankan unit test JVM (`:app:testDebugUnitTest`).
4. Mengecek ketersediaan GitHub Secrets untuk signing rilis:
   - **Jika Secrets lengkap** (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`) → build **`:app:assembleRelease`** dengan signing rilis asli → file `kas-stabil-v<version>-build.<n>-release-signed.apk`.
   - **Jika Secrets belum dikonfigurasi** → **fallback aman** ke **`:app:assembleDebug`** memakai `debug.keystore` (dipulihkan dari `debug.keystore.base64` atau debug keystore standar Android, **tanpa membuat kredensial rilis palsu**) → file `kas-stabil-v<version>-build.<n>-debug.apk`.
5. Memvalidasi APK hasil build (ukuran > 0, ekstensi `.apk`, keberadaan `AndroidManifest.xml` & `classes.dex`, bukan file AAB, `apksigner verify --print-certs`, serta menghitung checksum **SHA-256**).
6. Menghapus file keystore sementara (`if: always()`).
7. Mengunggah APK ke **GitHub Actions Artifacts** (masa simpan 30 hari sebagai cadangan).
8. Membuat **GitHub Release** dan melampirkan file **`.apk`** langsung sebagai file di bagian **Assets** (untuk unduhan langsung tanpa tautan pengalihan) beserta checksum SHA-256 di tabel informasi rilis.

---

## 2. Cara Menjalankan Build Manual

1. Buka repositori di GitHub: <https://github.com/adrianhavis391-lab/Kas-stabil>.
2. Masuk ke tab **Actions**.
3. Pilih workflow **Android APK Release** di panel kiri.
4. Klik tombol **Run workflow**, pilih branch **`main`**, lalu klik **Run workflow**.
5. Tunggu hingga status berubah hijau, lalu buka tab **Releases** untuk mengunduh APK.

---

## 3. Cara Mengatur GitHub Secrets (Untuk APK Release Signed)

Agar workflow menghasilkan **release APK signed** (bukan fallback debug):

1. Buka **Repository → Settings → Secrets and variables → Actions**.
2. Tambahkan **3 Repository Secrets** berikut:

| Nama Secret | Isi |
| --- | --- |
| `KEYSTORE_BASE64` | Isi file keystore `.jks` yang sudah diubah ke Base64 satu baris |
| `STORE_PASSWORD` | Password keystore |
| `KEY_PASSWORD` | Password alias kunci (`upload`) |

> **Penting**: Konfigurasi `signingConfigs.release` di `app/build.gradle.kts` menggunakan alias kunci **`upload`**. Pastikan keystore Anda memakai alias `upload`.

3. Pastikan izin workflow aktif di **Settings → Actions → General → Workflow permissions**:
   - Pilih **Read and write permissions**.
   - Klik **Save**.

---

## 4. Cara Membuat Keystore Baru (Jika Belum Punya)

Jalankan perintah berikut di komputer lokal (**jangan** simpan file `.jks` di dalam repositori Git):

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Lalu ubah file keystore ke format Base64 untuk dimasukkan ke Secret **`KEYSTORE_BASE64`**:

- **Linux / macOS**:
  ```bash
  base64 -w 0 my-upload-key.jks
  ```
  *(di macOS jika `-w 0` tidak tersedia: `base64 -i my-upload-key.jks | tr -d '\n'`)*
- **Windows (PowerShell)**:
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Clipboard
  ```

Simpan file `my-upload-key.jks` dan password-nya di tempat yang aman (password manager / backup offline).

---

## 5. Cara Mengunduh dan Memasang APK

1. Buka halaman Releases: <https://github.com/adrianhavis391-lab/Kas-stabil/releases>.
2. Pilih rilis terbaru (label `v1.1-build.<n>`).
3. Pada bagian **Assets**, unduh file **`.apk`**:
   - `kas-stabil-v...-release-signed.apk` → APK rilis yang sudah ditandatangani dengan keystore Secrets.
   - `kas-stabil-v...-debug.apk` → APK debug fallback (ditandai *Pre-release* di GitHub Releases agar mudah dibedakan).
4. Buka file `.apk` di ponsel Android, izinkan instalasi dari sumber ini bila diminta, lalu tekan **Instal**.

---

## 6. Mengatasi Kegagalan GitHub Actions

| Gejala / Error | Penyebab Umum | Solusi |
| --- | --- | --- |
| `403 Resource not accessible by integration` saat membuat Release | Izin `GITHUB_TOKEN` masih read-only | Buka **Settings → Actions → General → Workflow permissions** → pilih **Read and write permissions** |
| `Keystore was tampered with, or password was incorrect` | Secret `KEYSTORE_BASE64`, `STORE_PASSWORD`, atau `KEY_PASSWORD` salah / ada spasi berlebih | Buat ulang Base64 satu baris dan pastikan password serta alias `upload` cocok |
| `Keystore file '.../debug.keystore' not found` | File `debug.keystore` dan `debug.keystore.base64` keduanya hilang | Workflow sudah otomatis membuat debug keystore standar; pastikan step *Prepare signing keystore* berjalan sukses |
| `Failed to find Platform SDK with path: platforms;android-37.0` | SDK belum terpasang di runner | Workflow otomatis memanggil `sdkmanager "platforms;android-37.0" "build-tools;37.0.0"` |
| `Unit test failed` | Ada perubahan kode yang merusak rumus atau serialisasi JSON | Cek log step **Run unit tests**, perbaiki kode/test, lalu push ulang |
| Tidak ada release baru setelah push | Push dilakukan ke branch selain `main` | Push/merge perubahan ke branch `main`, atau jalankan manual lewat tab **Actions → Run workflow** |
