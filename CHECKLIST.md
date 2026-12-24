# Checklist Fase 1 — WEB STUDIO

Terakhir diperbarui: 2026-12-24 (versi 0.2.1)

Legenda:
- [x] = kode sudah ditulis di repo ini
- [ ] = belum selesai, atau belum bisa dibuktikan

Catatan penting: lingkungan pembuatan kode ini tidak punya Android SDK, Gradle, atau akses jaringan. Karena itu **tidak ada satu pun item di bawah yang sudah dikompilasi atau diuji di perangkat**. Bukti nyata hanya datang dari GitHub Actions (`gradle :app:testDebugUnitTest :app:assembleDebug`) dan dari uji di perangkat Android. Item "Verifikasi" di bawah wajib dicentang oleh hasil run yang nyata, bukan oleh pembacaan kode.

## A. Pondasi aplikasi (PRD bagian 10, Fase 1)

- [x] Setup proyek Android: Gradle, Compose, manifest dengan activity LAUNCHER, tema gelap sesuai PRD 7.2
- [x] Navigasi: Dashboard, Projects, Explorer (Navigation Compose, bottom bar sederhana)
- [x] Dashboard: total project, storage terpakai, layanan berjalan (selalu 0 di Fase 1), project terbaru, aksi cepat
- [x] Dashboard tidak menampilkan status server palsu (Terminal dinonaktifkan dengan label "Fase 5")
- [x] Penyimpanan lokal di `filesDir/web-studio/projects/<id>/` dengan `project.json`
- [x] Buat, daftar, ganti nama, dan hapus project (logika di `ProjectStorage`)
- [x] Dialog konfirmasi sebelum hapus project (PRD 5.2)
- [x] Impor ZIP lewat Storage Access Framework (file picker sistem)
- [x] Ekstraksi ZIP dengan pengamanan: path traversal, path absolut, symlink, batas jumlah entri, ukuran file, dan total ukuran
- [x] Ekstraksi ke folder staging, sehingga kegagalan tidak meninggalkan project setengah jadi
- [x] Project yang gagal diimpor dihapus otomatis (tidak ada project kosong yatim)
- [x] Arsip ZIP asli disimpan di `original/archive.zip` (PRD 5.2)
- [x] Deteksi dan lewati folder pembungkus tunggal (termasuk `__MACOSX`)
- [x] File explorer: telusuri folder, naik satu tingkat, tombol kembali sistem, ukuran file
- [x] Format ukuran byte di UI (`formatBytes`)

## B. Test otomatis (unit test JVM)

- [x] `ZipImporterTest`: arsip datar, folder pembungkus, traversal, absolut, symlink, file besar, terlalu banyak entri, arsip kosong, destinasi tidak kosong
- [x] `ProjectStorageTest`: buat/ganti nama/hapus, nama dan ID tidak valid, impor ZIP menyimpan arsip asli
- [x] `ProjectStorageUsageTest`: ukuran storage bertambah saat impor dan kembali ke nol saat hapus
- [x] `ProjectNamingTest`: pembuatan nama dari nama file ZIP
- [x] `FormattingTest`: format ukuran byte
- [ ] Verifikasi: semua unit test lulus di GitHub Actions. Run v0.2.0 gagal di kompilasi (import `navArgument` salah, sudah diperbaiki di v0.2.1); run ulang belum ada

## C. Hal yang ditunda atau belum selesai

- [ ] Duplicate project dan export project (PRD 5.2): di luar kriteria Fase 1, dijadwalkan kemudian
- [ ] Indeks Room / SQLite untuk metadata project: ditunda, `project.json` tetap jadi sumber kebenaran
- [ ] Folder `runtimes/`, `packages/`, `logs/`, `backups/`, `config/` (PRD bagian 9): belum dibuat, belum dibutuhkan di Fase 1
- [ ] Proteksi zip bomb berbasis rasio kompresi: belum ada, hanya batas absolut
- [x] Ikon aplikasi (launcher icon): dibuat dari `assets/brand/web-studio-icon.png`, termasuk adaptive icon (verifikasi di perangkat masih di bagian D)
- [x] Referensi desain target UI disimpan di `docs/design-reference/dashboard-target.png` (bukan status implementasi)
- [ ] Ekspor dan backup data: belum ada

## D. Verifikasi di perangkat (wajib sebelum Fase 1 dinyatakan selesai)

Kriteria penerimaan Fase 1 (PRD 10): "A user can import a ZIP, extract it, open the project, and browse its files."

- [ ] Build debug APK berhasil di GitHub Actions
- [ ] Aplikasi terbuka di Android ARM64 dan Dashboard tampil
- [ ] Impor ZIP HTML statis: project muncul, file terekstrak, explorer menampilkan isinya
- [ ] Impor ZIP bersarang (folder pembungkus tunggal): folder pembungkus terlewati
- [ ] Impor ZIP korup: muncul pesan error, tidak ada project yatim tersisa
- [ ] Impor ZIP path traversal (`../`): ditolak, tidak ada file keluar dari project
- [ ] Impor ZIP besar (mendekati batas): berjalan tanpa crash, pesan jelas jika melebihi batas
- [ ] Hapus project: dialog konfirmasi muncul, dan project hilang setelah dikonfirmasi
- [ ] Tutup dan buka ulang aplikasi: project dan file tetap ada (PRD 13, butir 16)

## E. Riwayat pengiriman

- 2026-12-24 (v0.2.1): perbaikan build. Run GitHub Actions v0.2.0 gagal di `:app:compileDebugKotlin` dengan "Unresolved reference 'navArgument'" dan 'type' di `WebStudioNavHost.kt`. Import diganti ke `androidx.navigation.navArgument`.
- 2026-12-24 (v0.2.0): Navigasi, dashboard, explorer, dialog konfirmasi, impor via file picker, tema, PRD ditulis ke README. Kode belum dikompilasi.
- Sebelumnya (v0.1.0): penyimpanan project, impor ZIP aman, daftar file, unit test untuk modul tersebut.
