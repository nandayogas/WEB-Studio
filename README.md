# WEB STUDIO

Status: **Fase 6 (Frontend dan Live Preview) — kode dan unit test ditulis, belum dikompilasi.** Fase 3 sampai 5 juga belum dikompilasi. Fase 1 dilaporkan teruji oleh pengguna. Fase 2 (editor) sudah ada di kode. Checklist lengkap ada di [CHECKLIST.md](CHECKLIST.md).

## Cara menjalankan

1. Buka folder ini di Android Studio. Android Studio akan membuat Gradle wrapper.
2. Jalankan unit test: `./gradlew :app:testDebugUnitTest`
3. Build APK debug: `./gradlew :app:assembleDebug`
4. Target: minSdk 26, targetSdk 34, ABI arm64-v8a, Kotlin 2.0.10, Jetpack Compose (BOM 2024.09.00).

Pada setiap push ke `main`, GitHub Actions (`.github/workflows/build.yml`) menjalankan test dan membangun APK debug. Hasil test dan APK bisa diunduh dari halaman run.

## Struktur kode

- `WebStudioApp.kt`: Application; menyediakan satu instance `ProjectStorage` di `filesDir/web-studio`.
- `MainActivity.kt`: satu activity Compose.
- `ui/WebStudioNavHost.kt`: navigasi Dashboard, Projects, dan Explorer.
- `ui/DashboardScreen.kt`, `ui/ProjectsScreen.kt`, `ui/ExplorerScreen.kt`: layar Fase 1.
- `ui/ProjectsViewModel.kt`: state dan operasi project; semua I/O di `Dispatchers.IO`.
- `ui/Components.kt`: dialog nama, dialog konfirmasi hapus, kartu statistik.
- `ui/theme/Theme.kt`: palet warna dari PRD 7.2.
- `importer/ZipImporter.kt`, `importer/PathGuard.kt`: impor ZIP yang aman.
- `storage/ProjectStorage.kt`: buat, daftar, ganti nama, hapus, impor, dan daftar file project.
- `storage/ProjectFiles.kt`: baca, tulis, buat, ganti nama, hapus, daftar, dan cari file di source (Fase 2).
- `editor/` dan `editor-src/`: CodeMirror 6 di WebView (Fase 2).
- `runtime/`: kontroler proses, log, port, probe runtime, kebijakan perintah, dan rencana instalasi dependency (Fase 5).
- `ui/ServicesScreen.kt`: layar Layanan (Fase 5).
- `preview/`: server statis loopback dan pemilihan preview (Fase 6). `ui/PreviewScreen.kt`: Live Preview dengan WebView (Fase 6).
- `detection/ProjectDetector.kt`: deteksi framework, runtime, package manager, dan referensi environment (Fase 3). Murni JVM.

## Ikon dan referensi desain

- Ikon aplikasi: sumber ada di [assets/brand/web-studio-icon.png](assets/brand/web-studio-icon.png) (1254×1254). Ikon launcher di `app/src/main/res/mipmap-*` dibuat dari sumber ini: versi adaptive (latar `#080B12`) untuk Android 8+, dan versi biasa untuk sisanya.
- Referensi desain (target UI, bukan kondisi saat ini): [docs/design-reference/dashboard-target.png](docs/design-reference/dashboard-target.png). Screenshot ini menunjukkan rancangan lengkap, termasuk terminal, database, dan live preview yang belum ada di Fase 1. Elemen tersebut hanya boleh diimplementasikan sesuai fasenya di PRD bagian 10, dan tidak boleh ditampilkan sebagai fungsi yang sudah berjalan.

## Catatan jujur

- Tidak ada yang sudah diuji di perangkat. Pernyataan "berfungsi" hanya boleh dibuat setelah item di bagian D checklist tercentang dengan bukti.
- Symlink dideteksi dengan membaca central directory melalui `ZipFile`, bukan `ZipInputStream`, karena mode streaming tidak menyimpan atribut Unix.
- Folder `runtimes/`, `packages/`, `logs/`, `backups/`, dan `config/` dari PRD bagian 9 belum dibuat karena belum dibutuhkan di Fase 1.

---

# PRD (Product Requirements Document)

Berikut salinan lengkap PRD WEB STUDIO versi 1.0. Dokumen ini adalah acuan untuk seluruh fase pengembangan.

PRODUCT REQUIREMENTS DOCUMENT (PRD)

WEB STUDIO

Build. Test. Perfect.

Version: 1.0
Product Type: Android Local Full-Stack Development Studio
Platform: Android ARM64
Primary Mode: Local Development
Project Status: Product Specification
Design Direction: Professional Cyber-Tech IDE

---

1. PRODUCT OVERVIEW

1.1 Product Vision

WEB STUDIO adalah aplikasi Android yang menyediakan lingkungan pengembangan website secara lokal dan terintegrasi.

Pengguna dapat mengimpor project website yang sudah ada, mengedit source code, mengatur environment variables, mengelola secret, menjalankan frontend dan backend, menghubungkan database yang didukung, serta melakukan pengujian website melalui browser lokal.

WEB STUDIO dirancang untuk menggabungkan pengalaman IDE, local development server, dan environment management dalam satu aplikasi Android.

1.2 Main Concept

Import → Detect → Configure → Install → Run → Preview → Debug

Pengguna tidak harus membuat website dari awal.

Contoh:

Pengguna memiliki "my-website.zip" yang berisi website Next.js dengan Firebase Authentication.

Pengguna mengimpor ZIP ke WEB STUDIO.

Aplikasi kemudian:

1. Mengekstrak project.
2. Menganalisis struktur project.
3. Mendeteksi Next.js dan Firebase.
4. Mengidentifikasi environment variables.
5. Meminta pengguna mengisi konfigurasi yang dibutuhkan.
6. Memeriksa runtime dan dependency.
7. Menjalankan project secara lokal jika kompatibel.
8. Menampilkan website melalui Live Preview.

1.3 Product Positioning

WEB STUDIO bukan sekadar text editor.

WEB STUDIO adalah:

- Android Code Editor.
- Local Development Environment.
- Project Runtime Manager.
- Environment Variable Manager.
- Secret Manager.
- Local Database Manager.
- Integrated Website Preview.
- Full-Stack Testing Workspace.

---

2. PRODUCT GOALS

Tujuan utama:

1. Menjalankan pengembangan website langsung dari Android.
2. Mengimpor project website dari ZIP.
3. Mendukung berbagai framework frontend dan backend secara bertahap.
4. Menyediakan konfigurasi environment seperti Vercel.
5. Menyediakan penyimpanan secret yang aman.
6. Menjalankan frontend dan backend secara lokal.
7. Menguji integrasi API dan database.
8. Menyediakan browser preview terintegrasi.
9. Mempermudah debugging dan pengelolaan project.
10. Memungkinkan project diekspor untuk deployment di platform lain.

Non-Goals

WEB STUDIO tidak bertujuan menjadi:

- Public hosting provider.
- VPS provider.
- Cloud deployment platform.
- Domain registrar.
- DNS management platform.
- Public server management platform.

Semua fitur utama berfokus pada pengembangan dan pengujian lokal.

---

3. TARGET PLATFORM

Specification| Requirement
Platform| Android
Architecture| ARM64
Root| Tidak wajib
Internet| Opsional, diperlukan untuk mengunduh dependency
Local Storage| Wajib
Local Runtime| Wajib
Browser Preview| Wajib
Cloud Hosting| Tidak termasuk
Public Deployment| Tidak termasuk

Aplikasi harus dapat membuka, mengedit, dan mengelola project lokal tanpa koneksi internet.

Pengunduhan dependency dan runtime tentu membutuhkan koneksi internet jika paket belum tersedia secara lokal.

---

4. USER EXPERIENCE

4.1 Main Workflow

OPEN WEB STUDIO
       |
       v
PROJECT DASHBOARD
       |
       v
IMPORT WEBSITE ZIP
       |
       v
EXTRACT PROJECT
       |
       v
PROJECT DETECTION
       |
       v
COMPATIBILITY CHECK
       |
       v
ENVIRONMENT CONFIGURATION
       |
       v
DEPENDENCY INSTALLATION
       |
       v
START LOCAL SERVICES
       |
       v
LIVE WEBSITE PREVIEW
       |
       v
TEST AND DEBUG

Setiap tahapan harus memberikan status yang jelas kepada pengguna.

Jika terjadi kegagalan, aplikasi harus menampilkan penyebab dan langkah penanganan yang relevan.

---

5. CORE FEATURES

5.1 Dashboard

Dashboard merupakan halaman utama aplikasi.

Informasi yang ditampilkan:

- Recent Projects.
- Total Projects.
- Running Services.
- Runtime Status.
- Recent Activity.
- Storage Usage.
- Quick Actions.

Quick Actions:

- Import ZIP.
- New Project.
- Open Project.
- Open Terminal.

Dashboard tidak boleh menampilkan status server yang tidak benar-benar berjalan.

5.2 Project Manager

Fungsi:

- Import project ZIP.
- Extract project.
- Create project.
- Open project.
- Rename project.
- Delete project.
- Duplicate project.
- Export project.
- Manage project files.

Project storage harus terisolasi berdasarkan project.

Contoh struktur:

WEB_STUDIO/
  projects/
    my-website/
      src/
      public/
      package.json
      .env
      .env.example
    another-project/
      ...

Aturan:

- Jangan menghapus file asli tanpa konfirmasi.
- Jangan mengubah struktur project secara otomatis tanpa alasan.
- Lindungi proses ekstraksi ZIP dari path traversal.
- Deteksi nested project directory.

5.3 Project Detection Engine

Aplikasi harus menganalisis project secara otomatis.

Frontend Targets

- HTML.
- CSS.
- JavaScript.
- React.
- Vite.
- Vue.
- Next.js.
- Angular.
- Svelte.

Backend Targets

- Node.js.
- Express.
- PHP.
- Python.
- Flask.
- FastAPI.

Detection Sources

- package.json.
- package-lock.json.
- pnpm-lock.yaml.
- yarn.lock.
- vite.config.
- next.config.
- angular.json.
- composer.json.
- requirements.txt.
- pyproject.toml.
- firebase.json.
- supabase/config.toml.

Hasil analisis harus menampilkan:

- Project Type.
- Detected Framework.
- Framework Version.
- Required Runtime.
- Package Manager.
- Dependency Status.
- Environment Requirements.
- Compatibility Status.

Deteksi tidak boleh mengklaim framework kompatibel hanya karena menemukan file konfigurasinya.

5.4 Code Editor

Editor merupakan bagian utama workspace.

Fitur:

- Syntax Highlighting.
- Multiple Tabs.
- File Explorer.
- Search in Files.
- Find and Replace.
- Line Numbers.
- Code Folding.
- Auto Indentation.
- Save Changes.
- File Rename.
- File Creation.
- File Deletion.
- Error Indicators.

Editor harus mendukung berbagai bahasa pemrograman secara bertahap.

Arsitektur editor harus memungkinkan penggunaan editor berbasis web seperti CodeMirror tanpa menjadikan editor sebagai keseluruhan aplikasi.

5.5 Integrated Terminal

Terminal digunakan untuk menjalankan perintah pengembangan.

Fitur:

- Command Input.
- Command Output.
- Error Output.
- Working Directory.
- Command History.
- Process Status.
- Stop Process.
- Clear Terminal.

Terminal harus terhubung ke runtime lokal yang benar-benar berjalan.

Jangan menampilkan terminal palsu atau hasil perintah simulasi.

Perintah berisiko harus memerlukan konfirmasi pengguna.

5.6 Environment Manager

Environment Manager adalah fitur inti WEB STUDIO.

Konsepnya menyerupai Environment Variables pada Vercel, tetapi konfigurasi digunakan untuk pengembangan lokal.

Environment Profiles

- Development.
- Testing.
- Production Preview.

Setiap profile memiliki konfigurasi terpisah.

Variable Management

Fitur:

- Add Variable.
- Edit Variable.
- Delete Variable.
- Search Variable.
- Import .env.
- Export .env.
- Generate .env.example.
- Validate Variables.
- Detect Missing Variables.

Contoh:

API_BASE_URL=http://127.0.0.1:4000
DATABASE_URL=sqlite:./dev.db
JWT_SECRET=your-local-secret

Variabel harus dapat dikaitkan dengan project dan profile yang benar.

Environment Injection

Saat project dijalankan:

1. WEB STUDIO membaca profile aktif.
2. Mengambil variable yang diperlukan.
3. Memisahkan konfigurasi frontend dan backend.
4. Menyuntikkan variable ke proses runtime yang sesuai.
5. Menjalankan service.

Secret backend tidak boleh diteruskan ke bundle frontend.

5.7 Secret Manager

Fitur untuk menyimpan kredensial sensitif.

Contoh:

- API Keys.
- Database Passwords.
- JWT Secrets.
- Private Tokens.
- Firebase Admin Credentials.
- Third-Party Credentials.

Persyaratan:

- Enkripsi saat penyimpanan.
- Android Keystore untuk pengelolaan kunci jika tersedia.
- Masking nilai secret.
- Reveal Secret dengan interaksi pengguna.
- Secure deletion sejauh memungkinkan.
- Tidak mencetak secret ke log.
- Tidak memasukkan private credentials ke frontend.

Secret Manager harus terintegrasi dengan Environment Manager.

Penting: Variabel frontend yang diekspos oleh framework bukan secret. Nilai yang masuk ke browser dapat diperiksa oleh pengguna.

5.8 Environment Assistant

Fitur analisis konfigurasi otomatis.

Assistant memeriksa:

- .env.example.
- .env files.
- package.json.
- Source code.
- Framework configuration.
- Firebase configuration.
- Supabase configuration.
- Database configuration.
- process.env references.
- import.meta.env references.

Assistant menampilkan:

Field| Description
Variable| Nama variable
Source| Lokasi referensi
Required| Wajib atau opsional
Configured| Sudah diisi atau belum
Sensitive| Apakah termasuk secret
Validation| Status pemeriksaan

Assistant tidak boleh mengarang API key atau kredensial.

Jika tidak yakin terhadap sebuah variable, tandai sebagai Manual Review.

5.9 Dependency Manager

Fitur:

- Detect Package Manager.
- Install Dependencies.
- View Dependencies.
- Update Dependencies.
- Installation Progress.
- Installation Logs.
- Compatibility Check.

Target awal:

- npm.
- pnpm.
- yarn.
- pip.

Dependency tidak boleh dipasang diam-diam ketika ZIP baru diimpor.

Pengguna harus mengetahui paket yang akan diunduh dan proses yang dijalankan.

5.10 Runtime Manager

Runtime Manager bertanggung jawab menjalankan aplikasi website.

Fitur:

- Runtime Detection.
- Runtime Installation.
- Runtime Version.
- Process Management.
- Port Management.
- Process Monitoring.
- Start.
- Stop.
- Restart.
- Runtime Logs.

Target runtime secara bertahap:

- Node.js ARM64.
- PHP.
- Python.

Runtime harus benar-benar diuji kompatibilitasnya dengan Android ARM64 dan batasan sistem operasi Android.

Jangan mengandalkan asumsi bahwa semua binary Linux desktop bisa berjalan di Android.

Tidak boleh menjadikan Termux sebagai dependency wajib.

5.11 Local Development Engine

Ini merupakan pusat pengendali seluruh service.

Tanggung jawab:

- Menjalankan frontend.
- Menjalankan backend.
- Menjalankan database lokal yang didukung.
- Mengatur environment injection.
- Mengelola port.
- Memantau proses.
- Mengumpulkan logs.
- Menghentikan service.

Kontrol utama:

- Start All.
- Stop All.
- Restart All.

Kontrol individual:

- Start Frontend.
- Stop Frontend.
- Start Backend.
- Stop Backend.
- Start Database.
- Stop Database.

Status service:

- Stopped.
- Starting.
- Running.
- Failed.
- Stopping.

Status hanya boleh berubah berdasarkan kondisi proses yang sebenarnya.

5.12 Database Manager

Database awal yang menjadi prioritas implementasi:

SQLite.

Fitur:

- Create Database.
- Open Database.
- View Database Information.
- Manage Database Files.
- Connection Status.
- Backup.
- Restore.
- Database Logs.

Database tambahan yang dapat diteliti dan dikembangkan:

- PostgreSQL.
- MySQL.
- MongoDB.

Database tambahan tidak boleh dinyatakan supported sebelum runtime dan koneksi lokal berhasil diuji di Android.

5.13 Live Preview

Live Preview menggunakan Android WebView.

Fitur:

- Open Local Website.
- Refresh.
- Responsive Preview.
- Desktop View.
- Tablet View.
- Mobile View.
- External Browser.
- Loading Indicator.
- Runtime Error Display.

Contoh alamat:

http://127.0.0.1:3000
http://127.0.0.1:4000

Port dapat berbeda berdasarkan project dan ketersediaannya.

Live Preview harus dapat terhubung dengan backend lokal sesuai konfigurasi project.

5.14 Logs and Diagnostics

Satu tempat untuk memantau:

- Runtime Logs.
- Frontend Logs.
- Backend Logs.
- Database Logs.
- Dependency Errors.
- Environment Errors.
- Port Conflicts.
- Project Compatibility Errors.

Log harus memiliki timestamp, kategori, dan level.

Secret harus disensor sebelum log ditampilkan atau disimpan.

---

6. FIREBASE INTEGRATION EXAMPLE

Skenario:

Pengguna mengimpor website Next.js yang menggunakan Firebase Authentication.

WEB STUDIO mendeteksi konfigurasi berikut:

NEXT_PUBLIC_FIREBASE_API_KEY=
NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN=
NEXT_PUBLIC_FIREBASE_PROJECT_ID=
NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET=
NEXT_PUBLIC_FIREBASE_MESSAGING_SENDER_ID=
NEXT_PUBLIC_FIREBASE_APP_ID=

Aplikasi kemudian:

1. Menganalisis referensi Firebase.
2. Mengidentifikasi variable yang diperlukan.
3. Menampilkan form konfigurasi.
4. Pengguna mengisi nilai Firebase miliknya.
5. Sistem memvalidasi kelengkapan.
6. Konfigurasi disimpan dalam profile lokal.
7. Runtime memuat konfigurasi yang sesuai.
8. Project dijalankan.
9. Pengguna menguji login melalui Live Preview.

Firebase Admin SDK dan service account private key harus tetap berada di backend.

Firebase client configuration bukan pengganti Firebase Security Rules.

---

7. UI/UX DESIGN SYSTEM

7.1 Visual Direction

Theme: Professional Dark Cyber-Tech IDE.

Karakter desain:

- Sangar.
- Futuristik.
- Profesional.
- Minimalis.
- Technical.
- High Contrast.
- Desktop IDE Inspired.

Hindari desain yang terlihat seperti dashboard template biasa.

7.2 Color Palette

Element| Color
Main Background| #080B12
Secondary Background| #0D1320
Panel Background| #111827
Border| #263247
Primary Accent| Electric Blue #168BFF
Secondary Accent| Deep Violet #795BFF
Success| Neon Green #19D68C
Warning| Amber #F5B942
Error| Crimson Red #FF465C
Primary Text| #F1F5F9
Secondary Text| #94A3B8

Tidak menggunakan pink sebagai warna utama.

7.3 Main Layout

Desktop / Large Screen

Layout:

1. Left Navigation.
2. Project Explorer.
3. Code Editor.
4. Integrated Terminal.
5. Live Preview.
6. Environment Panel.
7. Status Bar.

Android Mobile

Layout harus diadaptasi, bukan sekadar mengecilkan desktop UI.

Gunakan navigasi dan panel yang dapat dibuka sesuai kebutuhan.

Prioritaskan:

- Editor.
- Explorer.
- Terminal.
- Environment.
- Preview.

7.4 Main Navigation

- Dashboard.
- Projects.
- Editor.
- Terminal.
- Environment.
- Secrets.
- Database.
- Dependencies.
- Preview.
- Settings.

7.5 Workspace Header

Menampilkan:

- Current Project.
- Active Environment.
- Local Development Status.
- Runtime Version.
- Database Status.
- Start All.
- Stop All.

---

8. TECHNICAL ARCHITECTURE

8.1 Proposed Technology Stack

Layer| Proposed Technology
Android Application| Kotlin
UI Framework| Jetpack Compose
Code Editor| CodeMirror 6
Local Storage| Android App Storage
Application Database| SQLite / Room
Secret Encryption| Android Keystore
Browser Preview| Android WebView
Runtime Integration| Android-compatible ARM64 runtime
Process Management| Native process/runtime integration
Background Lifecycle| Android Foreground Service

Technology selection must be validated with a working technical prototype before committing to a final architecture.

8.2 Architecture Layers

WEB STUDIO ANDROID APP
          |
          v
APPLICATION LAYER
          |
          +-- Project Manager
          +-- Code Editor
          +-- Environment Manager
          +-- Secret Manager
          +-- Dependency Manager
          +-- Database Manager
          |
          v
LOCAL DEVELOPMENT CORE
          |
          +-- Runtime Manager
          +-- Process Manager
          +-- Port Manager
          +-- Environment Injector
          +-- Log Manager
          |
          v
LOCAL SERVICES
          |
          +-- Frontend
          +-- Backend
          +-- Database
          |
          v
LOCAL BROWSER PREVIEW

8.3 Android Lifecycle

Android can stop background processes or restrict background activity.

Therefore:

- Track process lifecycle.
- Handle application backgrounding.
- Provide a foreground service where appropriate.
- Display service interruption.
- Recover process state safely.
- Never assume a server remains active indefinitely.

---

9. PROJECT STORAGE STRUCTURE

Proposed internal storage:

web-studio/
|
+-- projects/
|   |
|   +-- my-website/
|   |   +-- source/
|   |   +-- .env
|   |   +-- .env.example
|   |   +-- project.json
|   |
|   +-- another-website/
|
+-- runtimes/
|
+-- packages/
|
+-- databases/
|
+-- logs/
|
+-- cache/
|
+-- backups/
|
+-- config/

Actual project files must remain accessible to the application's project manager.

Secrets should not be stored as ordinary plaintext in application metadata.

Imported projects must be isolated from one another.

---

10. DEVELOPMENT ROADMAP

Development must follow the following phases.

PHASE 1 — FOUNDATION

- Android project setup.
- Application navigation.
- Dashboard.
- Local storage.
- Project manager.
- ZIP import.
- ZIP extraction.
- File explorer.

Acceptance Criteria:
A user can import a ZIP, extract it, open the project, and browse its files.

PHASE 2 — CODE EDITOR

- Editor integration.
- Syntax highlighting.
- Multiple tabs.
- File editing.
- Search.
- Save.
- File operations.

Acceptance Criteria:
A user can edit and save real project files.

PHASE 3 — PROJECT DETECTION

- Framework detection.
- Runtime requirement detection.
- Package manager detection.
- Dependency manifest analysis.
- Environment reference analysis.
- Compatibility report.

Acceptance Criteria:
The system correctly identifies supported test projects and reports unsupported configurations honestly.

PHASE 4 — ENVIRONMENT AND SECRETS

- Environment variables.
- Multiple profiles.
- .env import/export.
- Missing variable detection.
- Environment Assistant.
- Secret encryption.
- Secret masking.

Acceptance Criteria:
A user can configure project variables and verify that secrets are not exposed in frontend bundles or logs.

PHASE 5 — RUNTIME ENGINE

- Runtime integration.
- Process management.
- Terminal.
- Dependency installation.
- Port management.
- Runtime logs.

Acceptance Criteria:
A verified runtime can execute a local development command and its actual process status is displayed.

PHASE 6 — FRONTEND DEVELOPMENT

- HTML/CSS/JS.
- Vite.
- React.
- Vue.
- Live Preview.

Acceptance Criteria:
A verified frontend project starts and loads in the embedded browser.

PHASE 7 — BACKEND DEVELOPMENT

- Node.js.
- Express.
- PHP.
- Python.
- API connection.
- Environment injection.

Acceptance Criteria:
A supported backend service runs locally and can be accessed by the frontend.

PHASE 8 — DATABASE

- SQLite integration.
- Database management.
- Connection testing.
- Backup.
- Restore.

Acceptance Criteria:
A test website can successfully connect to and use a supported local database.

PHASE 9 — FULL-STACK ORCHESTRATION

- Start All.
- Stop All.
- Restart All.
- Service health monitoring.
- Automatic port allocation.
- Unified logs.
- Project run configuration.

Acceptance Criteria:
A supported frontend and backend project can be started, monitored, tested, and stopped through one workspace.

PHASE 10 — STABILITY AND RELEASE

- Performance testing.
- Memory management.
- Android lifecycle testing.
- ZIP security testing.
- Runtime compatibility testing.
- Secret security testing.
- UI refinement.
- Error handling.
- Release preparation.

Acceptance Criteria:
All advertised features have reproducible test evidence on the target Android environment.

---

11. REQUIRED TEST PROJECTS

Create and maintain test projects for:

1. Static HTML.
2. Vite + React.
3. Vue + Vite.
4. Next.js.
5. Node.js + Express.
6. Frontend + Backend integration.
7. Firebase Authentication.
8. SQLite integration.

Every test project must have documented:

- Runtime requirements.
- Installation steps.
- Environment variables.
- Start command.
- Expected result.
- Actual test result.
- Known limitations.

Do not advertise a framework as supported merely because its files can be imported.

Import compatibility and execution compatibility are two different things.

---

12. NON-FUNCTIONAL REQUIREMENTS

Performance

- Fast application startup.
- Responsive editor.
- Background dependency installation.
- Efficient file operations.
- Controlled memory consumption.

Reliability

- Detect crashed processes.
- Preserve unsaved work where possible.
- Recover project state after application restart.
- Handle interrupted installations.
- Prevent accidental project corruption.

Security

- Isolate projects.
- Protect secrets.
- Validate imported ZIP files.
- Avoid arbitrary automatic execution.
- Require confirmation for destructive operations.
- Avoid exposing private credentials.

Usability

- Clear error messages.
- Simple project import.
- Easy environment configuration.
- Visible runtime state.
- Consistent mobile navigation.

---

13. RELEASE ACCEPTANCE CRITERIA

WEB STUDIO cannot be considered complete until the following workflow works on a real Android device:

1. Open WEB STUDIO.
2. Import a real website ZIP.
3. Extract the project.
4. Detect its framework.
5. Inspect runtime compatibility.
6. Configure environment variables.
7. Store secrets securely.
8. Install dependencies.
9. Start the frontend.
10. Start the backend if required.
11. Connect a supported database if required.
12. Open Live Preview.
13. Test website functionality.
14. Inspect logs.
15. Stop all services.
16. Reopen the project and verify its files and configuration remain available.

A screenshot or simulated UI is not sufficient proof of completion.

---

14. STRICT DEVELOPMENT RULES

All AI coding agents must follow these rules:

1. Read this PRD and AGENTS.md before implementation.
2. Audit the existing repository first.
3. Preserve working architecture and functionality.
4. Never replace the project with a UI-only mockup.
5. Implement one phase at a time.
6. Test each phase before continuing.
7. Do not fabricate successful test results.
8. Do not claim unsupported runtime compatibility.
9. Do not delete user data or project files.
10. Do not expose secrets.
11. Do not introduce public hosting or deployment features.
12. Document incomplete functionality.
13. Provide a clear implementation report after every phase.
14. Ask for approval before destructive changes or major architecture changes.

---

15. FINAL PRODUCT DEFINITION

WEB STUDIO is a complete local website development and testing environment for Android.

Its primary purpose is to let users bring their existing website projects into one application, configure their development environment, execute supported frontend and backend services, connect supported databases, and test everything locally before moving the finished project to a public hosting platform.

Product Identity:

WEB STUDIO

Tagline:

BUILD. TEST. PERFECT.

Core Workflow:

IMPORT ZIP. CONFIGURE ENVIRONMENT. RUN LOCALLY. TEST EVERYTHING.

Product Principle:

REAL CODE. REAL RUNTIME. REAL TESTING.

No fake terminal. No simulated server. No fabricated compatibility. No public hosting scope.
