# Nayze Studio Android

> Preview • Test • Monitor, dari HP

Status: **Rebuild dimulai. Belum ada kode untuk PRD ini.** Kode di repo ini masih berisi aplikasi Android WEB STUDIO dari PRD lama, yang mencakup hal-hal yang dilarang PRD ini (spawn dev server, terminal, dan penelusuran filesystem). Lihat [Catatan migrasi](#catatan-migrasi). Progres lengkap ada di [CHECKLIST.md](CHECKLIST.md).

## Ringkasan

Developer dan QA sering perlu mengecek website dari HP, baik untuk preview cepat di perangkat asli maupun untuk memantau hasil test yang berjalan di desktop atau CI. Nayze Studio Android berfokus pada tiga hal: preview website lokal lewat LAN, pemicu test jarak jauh, dan report viewer.

## Tujuan

- Preview website yang berjalan di LAN (laptop atau PC) langsung di HP, lewat WebView dengan device frame.
- Memicu test E2E yang berjalan di remote runner (Nayze Studio desktop atau CI).
- Menerima notifikasi real-time saat test selesai (PASS atau FAIL).
- API testing ringan dari HP.
- Pengelolaan secret dan env dengan Android Keystore.

## Di luar scope

- Menjalankan dev server di Android. Android sering mematikan proses latar belakang.
- Menjalankan Playwright secara lokal. Butuh Chromium penuh dan tidak layak di Android.
- Terminal atau shell.
- Penelusuran filesystem penuh, karena dibatasi scoped storage.
- Visual editing penuh (hanya terbatas).
- Deploy dan hosting.

## Target pengguna

| Persona | Kebutuhan utama |
|---|---|
| Solo developer dan QA | Cek hasil test sambil ngopi, preview cepat di perangkat asli |
| Freelancer | Demo ke klien langsung dari HP |
| Tim | Memantau CI atau Nayze Studio desktop dari HP |

## Fitur

### MVP (v0.1)

1. **LAN preview:** input IP:port laptop di LAN, lalu preview website lokal di HP dengan device preset.
2. **Remote test trigger:** pairing dengan Nayze Studio desktop (QR code atau IP + token), tombol "Run Test", dan hasil yang diperbarui secara real-time.
3. **Report viewer:** daftar riwayat test run dan detail per run.
4. **Secret manager:** env dan secret tersimpan terenkripsi di Android Keystore.

### Roadmap

| Versi | Fokus |
|---|---|
| v0.1 | LAN preview, remote trigger, report viewer |
| v0.2 | API tester, notifikasi FCM |
| v0.3 | Device emulation lanjutan, filter console |
| v0.4 | Multi-remote (beberapa proyek), pairing QR |
| v1.0 | Integrasi CI (GitHub Actions, GitLab CI) |

### Detail fungsi

**LAN preview**
- Input host dan port (contoh: `192.168.1.5:3000`).
- Scan LAN untuk menemukan dev server yang aktif (mDNS atau broadcast).
- Preview di WebView dengan viewport (iPhone SE dan 15, Pixel, iPad, custom), user agent override, kontrol zoom, dan tombol reload.
- Menangkap console log (`console.log`, error) dan network request (lewat `shouldInterceptRequest`).
- HTTP non-HTTPS di LAN diizinkan dengan peringatan.

**Remote test runner**
- Pairing lewat QR code atau IP + token.
- Daftar skenario dari proyek yang sudah di-pair.
- Tombol "Run" mengirim perintah ke remote. Remote menjalankan Playwright dan mengirim hasilnya kembali.
- Pembaruan real-time lewat WebSocket. Fallback: polling REST.
- Status per test: queued, running, PASS, atau FAIL.

**Notifikasi**
- FCM untuk push notification.
- Test selesai (PASS atau FAIL) dengan ringkasan.
- Test FAIL dengan prioritas tinggi dan screenshot preview.
- Perubahan status server (misalnya preview offline).
- Deep link ke report.

**Report viewer**
- Riwayat test run dari remote.
- Detail per langkah, durasi, dan screenshot.
- Filter berdasarkan PASS atau FAIL, proyek, dan tanggal.
- Ekspor PDF untuk dibagikan lewat WhatsApp atau email.
- Diff antar run.

**API tester** (v0.2)
- HTTP client: GET, POST, PUT, DELETE, PATCH.
- Header, body (JSON atau form), dan auth (Bearer, Basic).
- Koleksi tersimpan per proyek.
- Environment variables (base URL, token).
- Viewer response: status, header, body, dan timing.
- Memakai OkHttp atau Ktor. Tidak memakai Playwright.

**Secret manager**
- Env var (key-value) terenkripsi di Android Keystore, bukan SharedPreferences biasa.
- Enkripsi AES-256 dengan kunci di Keystore.
- Biometric lock untuk membuka secret.
- Nilai secret tersamarkan di UI.
- Filter pola secret pada console log WebView (dasar, belum redaksi penuh).
- Peringatan jika secret kedaluwarsa atau sudah dirotasi.

**Device emulation** (v0.3, preset dasar sudah masuk v0.1)
- Preset: iPhone SE, iPhone 15, Pixel 8, Galaxy S24, iPad, dan tablet.
- Lebar dan tinggi custom.
- Simulasi sentuh atau mouse.
- Zoom to fit.

## Persyaratan non-fungsional

| Kategori | Persyaratan |
|---|---|
| Min SDK | Android 8.0 (API 26) |
| Target SDK | Versi stabil terbaru |
| Ukuran APK | Di bawah 30 MB |
| Baterai | Preview idle di bawah 3% per jam |
| Performa WebView | Scroll 60 fps di preview |
| Offline | API tester berjalan offline. Preview membutuhkan LAN. |
| Keamanan | Secret di Keystore, TLS pinning opsional, biometric lock |
| Bahasa | Indonesia dan Inggris |

## Arsitektur

- **UI:** Jetpack Compose.
- **Preview:** Android WebView (Chromium bawaan). Bukan Playwright, tetapi cukup untuk render dan menangkap console.
- **Networking:** OkHttp atau Retrofit.
- **WebSocket:** OkHttp WebSocket untuk pembaruan test real-time.
- **Secret:** Android Keystore dan EncryptedSharedPreferences.
- **Notifikasi:** FCM.
- **Penyimpanan:** Room (SQLite) untuk cache report dan koleksi tersimpan.
- **Pairing:** pemindaian QR code (ZXing) atau input manual IP + token.
- **Protokol remote:** Nayze Studio desktop menyediakan endpoint REST dan WebSocket di LAN. Endpoint ini belum ada di repo ini.
- **Build:** Kotlin dan Gradle.

Yang tidak ada di Android: spawn dev server, Playwright, penelusuran filesystem proyek, dan terminal.

## Keamanan

- Secret di Android Keystore, tidak pernah plaintext di SharedPreferences.
- Biometric atau PIN untuk membuka aplikasi atau secret (opsional).
- Token pairing dienkripsi dan kedaluwarsa.
- TLS pinning ke remote studio (opsional).
- WebView sandbox: `file://` dinonaktifkan, hanya `http` dan `https` yang diizinkan.
- Console log difilter dengan pola secret. Ini tidak menggantikan redaksi penuh, jadi pengguna tetap perlu diedukasi.

## Cara menjalankan

Belum bisa dijalankan. Rencananya:

1. Buka folder ini di Android Studio.
2. Jalankan test: `./gradlew :app:testDebugUnitTest`
3. Build APK debug: `./gradlew :app:assembleDebug`

Perintah ini belum diuji untuk kode PRD ini.

## Catatan migrasi

- Kode WEB STUDIO di `app/`, `editor-src/`, `test-projects/`, dan `WEB-Studio-fase8.zip` masih ada. Kode ini menjalankan dev server, memiliki terminal, dan menelusuri filesystem. Semuanya dilarang PRD ini. Keputusan untuk menghapus atau memindahkannya belum diambil.
- Kode bagian `detection/` dan `env/` dari WEB STUDIO mungkin bisa dipakai ulang. Belum diperiksa.
- Remote desktop (Nayze Studio desktop) adalah produk terpisah. Repo ini tidak berisi kodenya.
- Screenshot referensi di `docs/design-reference/` menampilkan aksen pink. PRD ini tidak membahas warna. Palet belum ditetapkan.
