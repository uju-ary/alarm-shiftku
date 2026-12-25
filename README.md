# Alarm ShiftKu

Aplikasi alarm jadwal kerja untuk Android berbasis **Kotlin** dan **Jetpack Compose**, dirancang untuk jadwal shift bergilir, pembacaan dokumen PDF, dan tampilan yang bisa disesuaikan.

## Fitur Utama
- **Penjadwalan Shift & Alarm:** Mendukung kode shift (**MS2**, **MS3**, **MS4**), mesin rotasi alarm (`RotationAlarmEngine`, `WorkAlarmScheduler`), foreground service (`AlarmService`), serta receiver boot dan pengingat (`AlarmReceiver`, `BootReceiver`, `ReminderNotificationReceiver`).
- **Jadwal PDF:** Impor, parser, layar fitur, dan ekspor jadwal kerja berbasis PDF (`PdfScheduleParser`, `PdfScheduleFeatureScreens`, `PdfScheduleExporter`, `ScheduleStorage`).
- **Tema & Kustomisasi:** Mode terang, gelap, dan **AMOLED**, pilihan aksen warna (`HIJAU`, `KUNING`, `PINK`, `BIRU`, `ORANGE`), roda warna (`ColorWheelDialog`), dan penyimpanan preferensi UI.
- **Monetisasi & Utilitas:** Integrasi `AdMobManager` dan dukungan berbagi file (`file_paths.xml`).

## Informasi Rilis
- **Package Name:** `com.ujuary.AlarmShiftku`
- **Versi:** `1.0.0` (`versionCode = 1`)
- **Kompatibilitas:** `minSdk = 26` (Android 8.0 Oreo), `compileSdk = 35` & `targetSdk = 35` (Android 15), dapat terpasang di perangkat Android 16+.
- **Unduh APK:** Buka halaman **Releases** (`v1.0.0`) untuk mengunduh file `.apk`.

## Catatan Instalasi
- Karena `applicationId` berubah dari `com.example.workalarm`, aplikasi ini terpasang sebagai entri terpisah dari versi lama.
- Untuk mencegah alarm terlambat di latar belakang, izinkan notifikasi, alarm tepat waktu, dan akses baterai sesuai pengaturan HP.

## Iklan & Dukungan
- **Iklan (AdMob):** Aplikasi ini menyertakan iklan sebagai dukungan pemasukan untuk pemeliharaan kode, build, dan rencana publikasi di Google Play Store (bukan syarat wajib dari kebijakan Play Store).
- **Donasi:** [![Donasi](https://img.shields.io/badge/Donasi-Saweria-2563EB?style=for-the-badge)](https://saweria.co/GANTI_USERNAME_SAWERIA)
