# Alarm ShiftKu

**Alarm ShiftKu** adalah aplikasi alarm jadwal kerja untuk Android berbasis **Kotlin** dan **Jetpack Compose**. Dirancang untuk membantu pekerja shift mengatur rotasi jam kerja, membaca jadwal PDF, dan menyesuaikan tampilan layar tanpa ribet.

## Fitur & Fungsi Lengkap
- **Manajemen Shift & Rotasi:**
  - Mendukung label/kode shift bebas sesuai tempat kerja masing-masing (contoh: `MS2`, `MS3`, `MS4` — artinya tidak terikat pada satu format perusahaan tertentu).
  - Penyusunan rotasi kustom lewat `CustomRotationBuilder` dan model data di `RotationModels.kt`.
  - Penjadwalan dan eksekusi alarm melalui `WorkAlarmScheduler`, `RotationAlarmEngine`, dan `AlarmService`.
- **Ketahanan Alarm & Pengingat:**
  - `AlarmReceiver` untuk memicu alarm tepat waktu.
  - `BootReceiver` untuk memulihkan jadwal setelah HP restart.
  - `ReminderNotificationReceiver` untuk notifikasi pengingat.
- **Integrasi Jadwal PDF:**
  - `PdfScheduleParser` untuk membaca jadwal dari PDF.
  - `PdfScheduleFeatureScreens` untuk navigasi dan pratinjau jadwal.
  - `PdfScheduleExporter` untuk mengekspor jadwal.
  - `ScheduleStorage` untuk menyimpan jadwal lokal.
- **Tampilan & Kustomisasi:**
  - Dukungan mode terang, gelap, dan **AMOLED** (`ThemeColorManager`).
  - Pilihan aksen warna (`HIJAU`, `KUNING`, `PINK`, `BIRU`, `ORANGE`) serta `ColorWheelDialog`.
  - Pengaturan cepat per shift melalui `ShiftSettingsSheet`.
- **Berbagi File Terarah:**
  - Konfigurasi `FileProvider` (`app/src/main/res/xml/file_paths.xml`) terbatas pada file yang memang dibagikan/diekspor oleh fitur aplikasi.

## Keamanan, Privasi & Transparansi (100% Fokus Alarm Jadwal)
- **Tidak ada bajak file / penyadapan data:** Aplikasi ini **tidak** melakukan scan massal memori internal, tidak menyalin foto/chat/dokumen pribadi, dan tidak mengirim file HP pengguna ke server pihak ketiga.
- **Akses file berbasis aksi pengguna:** File PDF atau hasil ekspor hanya disentuh saat kamu sendiri memilih atau mengekspornya.
- **Sumber kode terbuka:** Kamu bisa meninjau langsung struktur folder `app/src` dan workflow build di repository ini.

## Spesifikasi & Rilis
- **Package Name:** `com.ujuary.AlarmShiftku`
- **Versi Saat Ini:** `1.0.0` (`versionCode = 1`)
- **Kompatibilitas Android:** `minSdk = 26` (Android 8.0 Oreo), `compileSdk = 35` & `targetSdk = 35` (Android 15), dapat terpasang di perangkat Android 16+.
- **Unduhan APK:** Tersedia di halaman **Releases** (`v1.0.0`).

## Panduan Singkat Instalasi & Izin
1. Unduh file `.apk` dari **Releases** `v1.0.0` dan pasang di perangkat Android.
2. Aktifkan izin **Notifikasi** dan **Alarm tepat waktu** (exact alarm).
3. Aktifkan **Mulai otomatis** di latar belakang (bila tersedia di ROM) dan set **Penggunaan baterai / konsumsi baterai** ke **Tidak ada batasan / Tidak dibatasi** agar alarm shift tidak terlewat.

## Iklan & Dukungan
- **Iklan (AdMob):** `AdMobManager` digunakan sebagai dukungan pemasukan untuk pemeliharaan kode, build, dan rencana publikasi di Google Play Store (bukan syarat wajib dari kebijakan Play Store).
- **Donasi:** [![Donasi](https://img.shields.io/badge/Donasi-Saweria-2563EB?style=for-the-badge)](https://saweria.co/ujuary)
