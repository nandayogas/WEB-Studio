# Checklist WEB STUDIO — Fase 1, 2, dan 3

Terakhir diperbarui: 2026-12-24 (versi 0.2.1, dengan kode Fase 2 dan Fase 3)

Legenda:
- [x] = kode sudah ditulis di repo ini, atau sudah dilaporkan teruji (lihat catatan di tiap bagian)
- [ ] = belum selesai, atau belum bisa dibuktikan

Catatan penting: lingkungan pembuatan kode ini tidak punya Android SDK, Gradle, Kotlin compiler, atau akses jaringan. Karena itu kode Fase 2 dan Fase 3 **belum dikompilasi di lingkungan ini**. Bukti resmi tetap datang dari GitHub Actions (`gradle :app:testDebugUnitTest :app:assembleDebug`) dan dari uji di perangkat Android.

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
- [x] `ProjectFilesTest` (Fase 2): baca/tulis UTF-8, penolakan path traversal, root tidak bisa dihapus, buat/ganti nama/hapus, tolak nama bentrok, tolak nama tidak valid, tolak file biner, pencarian, daftar file
- [x] `ProjectDetectorTest` (Fase 3): project kosong, HTML statis, Vite+React dengan pnpm, Next.js+Firebase, Express, nested frontend+backend Python, dependency tidak dikenali, package.json rusak, abaikan node_modules dan public/index.html, nilai .env tidak pernah masuk laporan
- [x] Verifikasi: semua unit test lulus di GitHub Actions (dilaporkan pengguna teruji; log run belum dilampirkan di repo)

## C. Hal yang ditunda atau belum selesai

- [ ] Duplicate project dan export project (PRD 5.2): di luar kriteria Fase 1, dijadwalkan kemudian
- [ ] Indeks Room / SQLite untuk metadata project: ditunda, `project.json` tetap jadi sumber kebenaran
- [ ] Folder `runtimes/`, `packages/`, `logs/`, `backups/`, `config/` (PRD bagian 9): belum dibuat, belum dibutuhkan sampai fase yang memerlukannya
- [ ] Proteksi zip bomb berbasis rasio kompresi: belum ada, hanya batas absolut
- [x] Ikon aplikasi (launcher icon): dibuat dari `assets/brand/web-studio-icon.png`, termasuk adaptive icon
- [x] Referensi desain target UI disimpan di `docs/design-reference/dashboard-target.png` (bukan status implementasi)
- [ ] Ekspor dan backup data: belum ada
- [ ] Error indicators di editor (PRD 5.4): belum ada
- [ ] Editor `editor-src` belum memakai lockfile, sehingga CI bisa menginstal versi dependency yang berbeda di setiap run
- [ ] Hasil deteksi belum disimpan ke project dan belum tampil di UI (lihat bagian G)

## D. Verifikasi di perangkat untuk Fase 1

Kriteria penerimaan Fase 1 (PRD 10): "A user can import a ZIP, extract it, open the project, and browse its files."

- [x] Build debug APK berhasil di GitHub Actions (dilaporkan pengguna teruji)
- [x] Aplikasi terbuka di Android ARM64 dan Dashboard tampil (dilaporkan pengguna teruji)
- [x] Impor ZIP HTML statis: project muncul, file terekstrak, explorer menampilkan isinya (dilaporkan pengguna teruji)
- [x] Impor ZIP bersarang (folder pembungkus tunggal): folder pembungkus terlewati (dilaporkan pengguna teruji)
- [x] Impor ZIP korup: muncul pesan error, tidak ada project yatim tersisa (dilaporkan pengguna teruji)
- [x] Impor ZIP path traversal (`../`): ditolak, tidak ada file keluar dari project (dilaporkan pengguna teruji)
- [x] Impor ZIP besar (mendekati batas): berjalan tanpa crash, pesan jelas jika melebihi batas (dilaporkan pengguna teruji)
- [x] Hapus project: dialog konfirmasi muncul, dan project hilang setelah dikonfirmasi (dilaporkan pengguna teruji)
- [x] Tutup dan buka ulang aplikasi: project dan file tetap ada (PRD 13, butir 16) (dilaporkan pengguna teruji)

Catatan: centang di atas berdasarkan laporan pengguna. Bukti per item (screenshot atau log) belum dicatat di repo. Sebaiknya dilampirkan sebelum rilis.

## E. Fase 2: Editor (PRD 10, Fase 2)

Kriteria penerimaan Fase 2: "A user can edit and save real project files."

- [x] Integrasi CodeMirror 6 di WebView (`editor-src/src/main.js`, dibundel ke `assets/editor/editor.js`)
- [x] Jembatan Kotlin ↔ JavaScript (`CodeEditor.kt`, `EditorScreen.kt`)
- [x] Syntax highlighting untuk html, css, js, jsx, ts, tsx, json, markdown (`EditorLanguage.kt`)
- [x] Beberapa tab dengan status kotor (●) dan dialog konfirmasi saat menutup tab atau keluar
- [x] Simpan lewat tombol atau Ctrl/Cmd+S, penulisan atomik lewat file sementara (`ProjectFiles.writeText`)
- [x] Buka file lewat daftar, dari Explorer, atau dari hasil pencarian
- [x] Cari di file aktif dan cari di seluruh project (`ProjectFiles.search`)
- [x] Line numbers, code folding, auto indent, dan find/replace lewat panel CodeMirror
- [x] Operasi file di backend: buat, ganti nama, hapus (`ProjectFiles`)
- [ ] Operasi file di UI Explorer: belum diperiksa ulang pada audit ini (`ExplorerScreen.kt`)
- [x] Dilaporkan pengguna teruji secara keseluruhan (rincian bukti per item belum dicatat)

## F. Fase 3: Project Detection (PRD 10, Fase 3)

Kriteria penerimaan Fase 3: "The system correctly identifies supported test projects and reports unsupported configurations honestly."

Kode ada di `app/src/main/java/com/webstudio/detection/ProjectDetector.kt`, dengan unit test di `app/src/test/java/com/webstudio/detection/ProjectDetectorTest.kt`.

Yang sudah ditulis:
- [x] Deteksi framework dari `package.json` (Next.js, Vite, React, Vue, Angular, Svelte, Express)
- [x] Deteksi Python (Flask, FastAPI) dari `requirements.txt` dan `pyproject.toml`
- [x] Deteksi PHP dari `composer.json`
- [x] Deteksi HTML statis dari `index.html`
- [x] Deteksi Firebase (`firebase.json`) dan Supabase (`supabase/config.toml`) sebagai catatan
- [x] Deteksi package manager dari lockfile (pnpm, yarn, npm, pip, composer)
- [x] Deteksi nested project directory; `node_modules`, `dist`, `build`, dan sejenisnya dilewati
- [x] Deteksi `node_modules` ada atau tidak (status dependency)
- [x] Referensi environment dari `process.env`, `import.meta.env`, `os.environ`, `getenv`, dan `$_ENV`
- [x] Deklarasi environment dari `.env` dan `.env.example`, hanya nama variabel yang diambil
- [x] Variabel yang dipakai tetapi tidak dideklarasikan (`missingEnv`)
- [x] Peringatan jika variabel ber-prefix publik (NEXT_PUBLIC_, VITE_, dan lainnya) memiliki nama yang terlihat seperti secret
- [x] Status kompatibilitas jujur: `RECOGNIZED_NOT_RUN` atau `NOT_RECOGNIZED`. Tidak ada status "supported" sebelum project dijalankan.

Belum ada:
- [ ] Verifikasi: unit test `ProjectDetectorTest` lulus di GitHub Actions (kode belum pernah dikompilasi di lingkungan ini)
- [x] Project test di `test-projects/` (HTML statis, Vite+React pnpm, Next.js+Firebase, Express, monorepo frontend+Flask, tidak dikenali) dengan `FixtureProjectsTest`
- [ ] Verifikasi: `FixtureProjectsTest` lulus di CI. Belum ada project Vue+Vite, SQLite, atau Firebase Authentication nyata.
- [ ] Deteksi runtime lebih rinci (versi Node, PHP, Python yang dibutuhkan) belum dibaca dari `engines`, `.nvmrc`, `.python-version`, atau `php` di `composer.json` secara terpisah
- [ ] Aturan Firebase dan Supabase hanya mencatat keberadaan file konfigurasi; isinya belum dianalisis
- [ ] Pemeriksaan variabel dihitung untuk seluruh source, belum dikaitkan ke project tertentu di monorepo
- [ ] Hasil deteksi belum disimpan ke `project.json` atau file terpisah
- [x] Layar laporan kompatibilitas di UI (`ui/DetectionScreen.kt`), dibuka lewat tombol "Deteksi" di Explorer. Belum diuji di perangkat.

## F2. Fase 4: Environment dan Secret (PRD 10, Fase 4)

Kriteria penerimaan Fase 4: "A user can configure project variables and verify that secrets are not exposed in frontend bundles or logs."

Yang sudah ditulis:
- [x] Tiga profil: Development, Testing, Production Preview (`env/EnvModels.kt`)
- [x] Tambah, ubah, dan hapus variabel per profil (`storage/EnvStore.kt`, `ui/EnvScreen.kt`)
- [x] Impor dan ekspor format .env (`env/DotEnv.kt`). Ekspor tidak pernah menulis nilai rahasia.
- [x] Nilai rahasia dienkripsi AES-256-GCM dengan kunci di Android Keystore (`security/AndroidKeystoreCipher.kt`). `env.json` hanya berisi nilai terenkripsi untuk variabel rahasia.
- [x] Masking di UI: rahasia tersembunyi sampai pengguna menekan "Lihat" (`env/EnvMasking.kt`)
- [x] Environment Assistant: status terisi atau belum, rahasia atau biasa, dan sumber referensi di kode (`env/EnvAssistant.kt`)
- [x] Deteksi variabel yang belum dideklarasikan (sudah ada sejak Fase 3, sekarang ditampilkan di layar Environment)
- [x] Fungsi redaksi untuk log (`EnvMasking.redact`), sebagai fondasi. Belum ada log yang memakainya.
- [x] Unit test: `DotEnvTest`, `EnvMaskingTest`, `EnvAssistantTest`, `EnvStoreTest` (store memakai cipher tiruan)

Belum ada atau belum terbukti:
- [ ] Verifikasi: `EnvStoreTest` dan test lain di Fase 4 lulus di CI
- [ ] Verifikasi di perangkat: enkripsi Keystore benar-benar bekerja (tidak bisa diuji di JVM)
- [ ] Verifikasi di perangkat: nilai rahasia tidak muncul di log aplikasi (belum ada logging yang diuji)
- [ ] Verifikasi: nilai rahasia tidak masuk bundle frontend. Ini baru bisa diperiksa setelah injeksi env ke runtime (Fase 5+).
- [ ] Profil Production Preview belum punya perilaku khusus. Hanya nama dan pemisahan data.
- [x] Impor .env lewat file picker sistem (tempel teks tetap tersedia). Batas ukuran 256 KB.
- [x] Jika kunci Keystore hilang, rahasia itu ditandai "tidak bisa dibuka" dan tidak menggagalkan profil. Nilai terenkripsi aslinya dipertahankan saat variabel lain diubah, dan rahasia bisa diisi ulang (`EnvStoreTest`).
- [x] Parser .env: nilai dalam kutip yang diikuti komentar (`"abc" # catatan`) terbaca benar (`DotEnvTest`)

## H. Fase 5: Runtime Engine (PRD 10, Fase 5)

Kriteria penerimaan Fase 5: "A verified runtime can execute a local development command and its actual process status is displayed."

Yang sudah ditulis:
- [x] Kontroler proses (`runtime/ServiceController.kt`): start dan stop. Status diturunkan dari proses nyata: STARTING, lalu RUNNING saat port menerima koneksi, STOPPED jika kode keluar 0, FAILED jika tidak.
- [x] Port (`runtime/PortManager.kt`): alokasi port bebas, variabel `PORT` disuntikkan ke proses, dan cek port aktif.
- [x] Log (`runtime/LogBuffer.kt`): buffer berukuran tetap dengan waktu, sumber, dan level. Output disensor dengan `EnvMasking` sebelum disimpan.
- [x] Deteksi runtime (`runtime/RuntimeProbe.kt`): hanya nama dari daftar putih yang diperiksa (node, npm, pnpm, yarn, python3, pip, php, composer).
- [x] Perintah berisiko perlu konfirmasi (`runtime/CommandPolicy.kt`).
- [x] Instalasi dependency (`runtime/DependencyPlan.kt`): perintah dari package manager yang terdeteksi. Selalu meminta konfirmasi, dan dibatalkan jika tool-nya tidak ada di perangkat.
- [x] Env profil Development disuntikkan ke proses. Nilai rahasia disensor di log.
- [x] Layar Layanan (`ui/ServicesScreen.kt`) dan tombol "Layanan" di Explorer.
- [x] Unit test: `LogBufferTest`, `PortManagerTest`, `RuntimeProbeTest`, `ServiceControllerTest` (menjalankan proses sungguhan), `CommandPolicyTest`, `DependencyPlanTest`.

Belum ada atau belum terbukti:
- [ ] Verifikasi CI: kode Fase 5 belum dikompilasi di lingkungan pembuatan (tanpa Kotlin, Gradle, atau Android SDK).
- [ ] Verifikasi di perangkat: Node dan npm tidak dibundel. Di HP tanpa Termux, runtime biasanya tidak tersedia, dan layar akan menampilkan itu apa adanya. Runtime ARM64 (PRD 5.10) belum diintegrasikan.
- [ ] Proses anak tidak ikut dihentikan. `sh -c` hanya membunuh proses pembungkus, sehingga `node` yang dilahirkan `npm` bisa tetap hidup. Perlu process group atau pemantauan pohon proses.
- [ ] Layanan berhenti saat aplikasi masuk background. Foreground Service (PRD 8.3) belum dibuat.
- [ ] Frontend dan backend belum dipisah menjadi dua layanan. Saat ini satu layanan "web" per project.
- [ ] Terminal interaktif belum ada: setiap layanan menjalankan satu perintah, tanpa stdin dan tanpa riwayat perintah.
- [ ] Tombol Terminal di Dashboard masih nonaktif.
- [ ] Pemisahan env frontend dan backend (PRD 5.6) belum ada: semua variabel Development disuntikkan ke satu proses.
- [ ] Live Preview (Fase 6) belum ada.

## I. Fase 6: Frontend Development dan Live Preview (PRD 10, Fase 6)

Kriteria penerimaan Fase 6: "A verified frontend project starts and loads in the embedded browser."

Yang sudah ditulis:
- [x] Perbaikan dari Fase 5: izin `INTERNET` ditambahkan ke manifest. Sebelumnya `npm install` dan WebView tidak bisa mengakses jaringan.
- [x] Cleartext HTTP hanya untuk loopback (`res/xml/network_security_config.xml`). Di Android, `http://127.0.0.1` tanpa ini diblokir.
- [x] Server statis (`preview/StaticServer.kt`): hanya GET dan HEAD, hanya 127.0.0.1, tolak `..` dan versi ter-encode, tolak symlink yang keluar dari project, file yang namanya diawali titik (misalnya `.env`) tidak dilayani, tidak ada daftar folder.
- [x] Pilihan preview (`preview/PreviewPlan.kt`): project statis memakai server statis. Frontend dengan script `dev` memakai dev server. Project yang tidak bisa dipratinjau mendapat alasan yang jujur.
- [x] Vite dan Next.js diberi argumen port dari variabel `PORT`, karena keduanya tidak membacanya secara otomatis.
- [x] Live Preview (`ui/PreviewScreen.kt`) memakai WebView. Halaman dimuat hanya setelah dev server berstatus RUNNING dari proses nyata. Tautan ke host lain dibuka di browser luar. `allowFileAccess` dimatikan.
- [x] Mode Desktop, Tablet (768dp), dan Mobile (390dp). Tombol muat ulang dan buka di browser.
- [x] Error dari runtime ditampilkan dari log (level ERROR, tiga terakhir).
- [x] Rute navigasi dan tombol "Pratinjau" di Explorer.
- [x] Unit test: `StaticServerTest` (menjalankan server sungguhan dan menguji traversal, symlink, dotfile, metode, dan HEAD), `PreviewPlanTest`.

Belum ada atau belum terbukti:
- [ ] Verifikasi CI: kode Fase 6 belum dikompilasi di lingkungan pembuatan.
- [ ] Verifikasi di perangkat: halaman statis dan Vite/React dimuat di WebView. Acceptance criteria Fase 6 belum terbukti.
- [ ] React, Vue, dan frontend lain membutuhkan Node di perangkat. Itu belum tersedia (lihat Fase 5).
- [ ] Framework selain Vite dan Next.js (Vue, Angular, Svelte) belum punya argumen port. Port yang dialokasikan mungkin tidak pernah aktif, sehingga status tertahan di STARTING. Pesan "Menunggu port aktif" sudah ditampilkan.
- [ ] Hot reload (WebSocket Vite) belum diuji.
- [ ] Server statis membaca seluruh file ke memori. Untuk file besar ini tidak ideal.
- [ ] Hanya satu halaman pratinjau. Tidak ada devtools dan tidak ada riwayat navigasi.
- [ ] Koneksi ke backend (Fase 7) belum ada.
- [ ] Pemisahan env frontend dan backend (PRD 5.6) belum ada. Semua variabel Development disuntikkan ke satu proses.

## Fase 7: Backend Development

- [x] Ditulis: perintah backend Express, Flask, FastAPI, PHP; panel Backend; URL API dan env untuk frontend.
- [ ] Verifikasi CI dan perangkat. Acceptance criteria belum terbukti.
- [ ] Butuh node/python3/php yang bisa diakses aplikasi.
- [ ] CORS harus diaktifkan di kode backend.
- [ ] Server PHP tanpa folder public ikut melayani dotfile (hanya di 127.0.0.1).

## Fase 8: Database

- [x] Ditulis: Database Manager SQLite (buat, uji, aktifkan, backup, pulihkan, hapus), SQLITE_PATH ke backend, situs uji `test-projects/php-sqlite`.
- [ ] Verifikasi CI dan perangkat. Acceptance criteria belum terbukti (butuh PHP dengan pdo_sqlite).
- [ ] Belum ada: penampil isi tabel, ekspor backup, pilihan backup selain yang terbaru.

## G. Riwayat pengiriman

- 2026-12-25 (Fase 6): server statis loopback, pilihan preview, Live Preview WebView, izin INTERNET dan network security config (perbaikan Fase 5), serta unit test. Belum dikompilasi.
- 2026-12-25 (Fase 5): inti runtime (log, port, probe, kontroler proses), layar Layanan, instalasi dependency dengan konfirmasi, dan unit test. Belum dikompilasi.
- 2026-12-25 (Fase 4, lanjutan): penanganan kunci Keystore hilang, impor .env lewat file picker, perbaikan parser komentar setelah nilai kutip, dan test baru. Belum dikompilasi.
- 2026-12-24 (Fase 4): env profil, .env, masking, Environment Assistant, enkripsi Keystore, layar Environment, dan unit test ditulis. Belum dikompilasi.
- 2026-12-24 (Fase 3, kode): `ProjectDetector` dan unit test ditulis. Belum dikompilasi atau dijalankan. Tidak ada layar UI untuk laporan ini.
- 2026-12-24 (checklist): centang Fase 1 dan 2 berdasarkan laporan pengguna. Bukti per item belum dilampirkan.
- 2026-12-24 (v0.2.1): perbaikan build. Run GitHub Actions v0.2.0 gagal di `:app:compileDebugKotlin` dengan "Unresolved reference 'navArgument'" dan 'type' di `WebStudioNavHost.kt`. Import diganti ke `androidx.navigation.navArgument`.
- 2026-12-24 (v0.2.0): Navigasi, dashboard, explorer, dialog konfirmasi, impor via file picker, tema, PRD ditulis ke README. Kode belum dikompilasi.
- Sebelumnya (v0.1.0): penyimpanan project, impor ZIP aman, daftar file, unit test untuk modul tersebut.
