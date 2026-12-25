# Checklist Nayze Studio Android

Dasar: PRD Nayze Studio Android.

Terakhir diperbarui: 2026-12-25

Legenda:
- [x] = selesai dan dibuktikan (kode, test, atau uji di perangkat dengan catatan)
- [ ] = belum dikerjakan, atau belum bisa dibuktikan

Status umum: **Fase 1 (LAN preview) dan sebagian Fase 4 (secret manager) kodenya sudah ditulis di `nayze-android/`, tetapi belum dikompilasi dan belum diuji di perangkat.** Item lain masih [ ]. Kode WEB STUDIO di repo ini tidak dihitung sebagai progres karena melanggar non-goals PRD ini.

## 0. Keputusan dan prasyarat

- [ ] Nasib kode WEB STUDIO di repo: dihapus, dipindah, atau dipakai ulang sebagian (perlu persetujuan)
- [ ] Kontrak protokol remote: endpoint REST dan WebSocket yang diekspos Nayze Studio desktop (PRD 8). Harus disepakati sebelum implementasi 2
- [ ] Pemilik dan timeline endpoint remote desktop (PRD 10 mengasumsikan 1 backend dev)
- [ ] Proyek Firebase untuk FCM, termasuk `google-services.json`
- [ ] Palet warna dan gaya visual (PRD tidak membahas; screenshot referensi menampilkan aksen pink)
- [ ] Bahasa default dan strategi i18n Indonesia dan Inggris (PRD 7)
- [ ] Format QR pairing dan masa berlaku token (PRD 6.2, 9)

## 1. Fondasi aplikasi

- [ ] Proyek Android dengan Kotlin, Jetpack Compose, dan min SDK 26
- [ ] Navigasi dasar Compose
- [ ] Room (SQLite) untuk cache report dan koleksi
- [ ] Konfigurasi build: APK debug di bawah 30 MB (diukur)
- [ ] CI untuk test dan build APK
- [ ] Konfigurasi i18n Indonesia dan Inggris

## 2. MVP v0.1, fitur 1: LAN preview (PRD 6.1, 10)

- [x] Input host dan port (misalnya `192.168.1.5:3000`) (kode ditulis, belum dikompilasi)
- [x] Preview di WebView (kode ditulis, belum dikompilasi)
- [x] Device preset: iPhone SE, iPhone 15, Pixel 8, Galaxy S24, iPad, dan Tablet (kode ditulis, belum dikompilasi)
- [ ] Device custom (lebar dan tinggi sendiri): belum ditulis
- [x] Device frame di sekitar preview (kode ditulis, belum dikompilasi)
- [x] Kontrol zoom (kode ditulis, belum dikompilasi)
- [x] Tombol reload (kode ditulis, belum dikompilasi)
- [ ] User agent override: belum ditulis
- [x] Menangkap console log (`console.log`, error) (kode ditulis, belum dikompilasi)
- [x] Menangkap network request lewat `shouldInterceptRequest` (hanya URL dan method, belum status code) (kode ditulis, belum dikompilasi)
- [x] Peringatan untuk HTTP non-HTTPS di LAN (kode ditulis, belum dikompilasi)
- [x] Sandbox WebView: `file://` dinonaktifkan, hanya `http` dan `https` (kode ditulis, belum dikompilasi)
- [ ] Scan LAN (mDNS atau broadcast) untuk menemukan dev server aktif. Ditandai sebagai "Should" di PRD 6.1, tetapi sudah ada di bagian fungsi.
- [ ] Uji di perangkat: preview website di LAN tampil di HP

## 3. MVP v0.1, fitur 2: Remote test trigger (PRD 6.2, 10)

- [ ] Pairing lewat QR code (ZXing)
- [ ] Pairing manual lewat IP dan token
- [ ] Token pairing dienkripsi dan kedaluwarsa
- [ ] Daftar skenario dari proyek yang sudah di-pair
- [ ] Tombol "Run" mengirim perintah ke remote
- [ ] Pembaruan status real-time lewat WebSocket (OkHttp)
- [ ] Fallback polling REST
- [ ] Status per test: queued, running, PASS, FAIL
- [ ] Uji di perangkat: Run Test dari HP, hasil tampil di HP
- [ ] Pairing selesai dalam 30 detik (PRD 12, diukur)

## 4. MVP v0.1, fitur 3: Report viewer (PRD 6.4, 10)

- [ ] Daftar riwayat test run dari remote
- [ ] Detail per langkah dengan durasi
- [ ] Screenshot per langkah
- [ ] Filter berdasarkan PASS atau FAIL, proyek, dan tanggal
- [ ] Cache report di Room untuk dibuka saat offline

## 5. MVP v0.1, fitur 4: Secret manager (PRD 6.6, 9, 10)

- [x] Env var key-value tersimpan terenkripsi (kunci di Keystore) (kode ditulis, belum dikompilasi)
- [x] Enkripsi AES-256-GCM dengan kunci di Keystore (kode ditulis, belum dikompilasi)
- [x] Tidak ada plaintext di file penyimpanan (dicakup unit test dengan cipher tiruan) (kode ditulis, belum dikompilasi)
- [ ] Biometric lock untuk membuka secret
- [ ] Nilai secret tersamarkan di UI
- [ ] Filter pola secret di console log WebView (fungsi `SecretMasking.redact` sudah ada, belum dipasang ke `PreviewLog`)
- [ ] Peringatan jika secret kedaluwarsa atau sudah dirotasi (v0.2 bila perlu)
- [ ] Uji: secret tidak muncul di log aplikasi

## 6. Kriteria penerimaan MVP v0.1 (PRD 10)

- [ ] LAN preview dan device preset berjalan di perangkat asli
- [ ] Remote test trigger dan hasil real-time berjalan dengan desktop atau CI
- [ ] Report viewer menampilkan riwayat dan detail
- [ ] Secret tersimpan terenkripsi di Keystore
- [ ] Time-to-preview dari HP di bawah 15 detik (PRD 12, diukur)

## 7. Should have (PRD 5, prioritas kedua)

- [ ] Console log dari WebView preview (sudah di fitur 1, ditandai ulang untuk verifikasi)
- [ ] Riwayat test run (sudah di fitur 3, ditandai ulang untuk verifikasi)
- [ ] API tester: GET, POST, PUT, DELETE, PATCH (v0.2)
- [ ] API tester: header, body JSON atau form, auth Bearer dan Basic (v0.2)
- [ ] Koleksi API tersimpan per proyek (v0.2)
- [ ] Environment variables untuk API tester (base URL, token) (v0.2)
- [ ] Viewer response: status, header, body, timing (v0.2)

## 8. Nice to have (PRD 5, prioritas ketiga)

- [ ] Share screenshot preview ke tim
- [ ] Webhook dari CI (GitHub Actions dan lainnya), v1.0

## 9. Notifikasi (PRD 6.3, v0.2)

- [ ] FCM terintegrasi dan token terdaftar
- [ ] Notifikasi test selesai (PASS atau FAIL) dengan ringkasan
- [ ] Notifikasi FAIL dengan prioritas tinggi dan screenshot
- [ ] Notifikasi perubahan status server (preview offline)
- [ ] Deep link dari notifikasi ke report
- [ ] Foreground service hanya saat test aktif, dan disconnect saat idle (PRD 13)

## 10. Device emulation lanjutan (PRD 6.7, v0.3)

- [ ] Preset tambahan: Galaxy S24 dan lainnya
- [ ] Simulasi sentuh atau mouse
- [ ] Zoom to fit

## 11. Multi-remote dan pairing lanjutan (v0.4)

- [ ] Beberapa remote atau proyek sekaligus
- [ ] Pairing QR yang lebih lengkap

## 12. Integrasi CI (v1.0)

- [ ] Integrasi GitHub Actions
- [ ] Integrasi GitLab CI

## 13. Keamanan (PRD 9)

- [ ] Secret tidak ada di SharedPreferences biasa (diuji)
- [ ] Biometric atau PIN opsional (diuji)
- [ ] Token pairing terenkripsi dan kedaluwarsa (diuji)
- [ ] TLS pinning ke remote (opsional)
- [ ] WebView sandbox sesuai PRD (diuji)
- [ ] Filter console log untuk pola secret (diuji)

## 14. Non-fungsional (PRD 7)

- [ ] Min SDK 26 (diuji di perangkat API 26)
- [ ] Ukuran APK di bawah 30 MB (diukur)
- [ ] Baterai preview idle di bawah 3% per jam (diukur)
- [ ] Scroll 60 fps di preview (diukur)
- [ ] API tester berjalan offline (diuji)
- [ ] Bahasa Indonesia dan Inggris

## 15. Metrik keberhasilan (PRD 12)

- [ ] Time-to-preview di bawah 15 detik (diukur)
- [ ] Pairing di bawah 30 detik (diukur)
- [ ] Retensi 7 hari di atas 40%
- [ ] Crash-free sessions di atas 99%
- [ ] APK di bawah 30 MB

## 16. Risiko (PRD 13)

- [ ] Fitur WebView yang tidak lengkap didokumentasikan sebagai batasan
- [ ] Remote desktop harus selalu menyala: fallback cloud runner dicatat sebagai opsi masa depan
- [ ] LAN discovery tidak andal: input manual dan QR selalu tersedia
- [ ] Baterai terkuras oleh WebSocket: disconnect saat idle
- [ ] Secret bocor lewat console WebView: filter dan edukasi pengguna
- [ ] Fragmentasi Android: uji di 3 sampai 4 perangkat utama

## Riwayat

- 2026-12-25: Fase 4 (secret manager, sebagian) ditulis di `nayze-android/`: penyimpanan terenkripsi per profil, cipher Keystore, masking dan deteksi nama, serta unit test. UI, biometric, dan pemasangan redaksi ke console belum ada. Belum dikompilasi.

- 2026-12-25: Fase 1 (LAN preview) ditulis di `nayze-android/`: parser host:port, preset viewport, WebView dengan zoom dan console, serta unit test. Belum dikompilasi.

- 2026-12-25: PRD Nayze Studio Android diterima dan menggantikan PRD desktop sebelumnya. README dan checklist ditulis ulang dari PRD ini. Belum ada kode untuk PRD ini.
