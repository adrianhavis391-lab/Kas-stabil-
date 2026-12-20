# Kas Stabil

[![Android APK Release](https://github.com/adrianhavis391-lab/Kas-stabil/actions/workflows/android-release.yml/badge.svg)](https://github.com/adrianhavis391-lab/Kas-stabil/actions/workflows/android-release.yml)

**Kas Stabil** adalah aplikasi buku kas harian Android (Kotlin + Jetpack Compose) yang ringan, bebas iklan, dan bekerja sepenuhnya secara lokal (*offline-first*) untuk pekerja dengan penghasilan harian tidak menentu. Aplikasi ini merangkum pemasukan, pengeluaran, pos tetap bulanan, dan dana buffer menjadi satu angka praktis: **Jatah aman hari ini**.

## Teknologi

- **Platform**: Native Android (Kotlin `2.4.21`)
- **UI**: Jetpack Compose + Material Design 3 (Tema Terang / Gelap / Ikuti Sistem)
- **Database & Preferensi**: Room (`2.7.0`, KSP) + DataStore Preferences (`1.1.7`)
- **Serialisasi Backup**: Moshi (`1.15.2`) — JSON skema v2 (kompatibel v1)
- **Build System**: Gradle `9.3.1`, AGP `9.1.1`, JDK `21` (`minSdk 24`, `compileSdk 37`, `targetSdk 37`)

## Unduh APK (Rilis Otomatis)

Setiap push ke branch **`main`** otomatis menjalankan pengujian, membangun APK Android, memvalidasi tanda tangan dengan `apksigner`, lalu melampirkan file `.apk` ke halaman Releases:

- **GitHub Releases**: <https://github.com/adrianhavis391-lab/Kas-stabil/releases>
- **Panduan Release & Signing Secrets**: [`docs/GITHUB_RELEASE.md`](docs/GITHUB_RELEASE.md)

## Menjalankan Lokal

```bash
# Jalankan unit test rumus & backup JSON
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```
kontributor: 
- https://github.com/adrnhvis
- https://github.com/adrianhavis391-lab
