# WEB STUDIO — Fase 1 (Fondasi)

Status: kode fondasi Fase 1 sudah ditulis, tetapi **belum dikompilasi dan belum diuji di perangkat**. Lingkungan tempat kode ini dibuat tidak memiliki Android SDK dan tidak punya akses jaringan untuk mengunduh dependency.

## Isi

- `importer/ZipImporter.kt`: impor ZIP dengan pengamanan path traversal, path absolut, symlink, batas jumlah entri, ukuran file, dan total ukuran. Ekstraksi dilakukan ke folder staging, lalu folder pembungkus tunggal dilewati.
- `importer/PathGuard.kt`: memastikan path tetap berada di dalam folder project.
- `storage/ProjectStorage.kt`: buat, daftar, ganti nama, dan hapus project; impor ZIP dengan penyimpanan arsip asli; daftar file di dalam source.
- Unit test untuk kedua modul.

## Cara menjalankan

1. Buka folder ini di Android Studio. Android Studio akan membuat Gradle wrapper.
2. Jalankan unit test: `./gradlew :app:testDebugUnitTest`
3. Target: minSdk 26, targetSdk 34, ABI arm64-v8a.

## Checklist Fase 1 (PRD bagian 8 dan 10)

- [x] Struktur penyimpanan project (sebagian; lihat catatan)
- [x] Buat, daftar, ganti nama, dan hapus project (logika)
- [x] Impor ZIP dengan pengamanan path, symlink, dan batas ukuran
- [x] Deteksi folder pembungkus tunggal
- [x] Daftar file (backend file explorer)
- [ ] Navigasi dan dashboard (Jetpack Compose)
- [ ] UI file explorer
- [ ] Dialog konfirmasi sebelum hapus project (saat ini hanya didokumentasikan di kode)
- [ ] Indeks Room (ditunda; `project.json` sebagai sumber kebenaran sementara)
- [ ] Pengujian di perangkat Android dengan: HTML statis, ZIP bersarang, ZIP korup, ZIP path traversal, dan ZIP besar

## Catatan

- Folder `runtimes/`, `packages/`, `logs/`, `backups/`, dan `config/` dari PRD bagian 9 belum dibuat karena belum dibutuhkan di Fase 1.
- Pemeriksaan rasio kompresi (proteksi zip bomb) belum ada; saat ini hanya batas absolut.
- Symlink dideteksi dengan membaca central directory melalui `ZipFile`, bukan `ZipInputStream`, karena mode streaming tidak menyimpan atribut Unix.
