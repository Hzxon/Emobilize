EMOBILIZE - Mobile Task & Schedule Management
IF570L Lab Mobile Application Programming - Ujian Akhir Semester


a. DESKRIPSI SINGKAT APLIKASI

Emobilize adalah aplikasi Android untuk mengelola tugas harian dan
menyusun jadwal di kalender. Aplikasi ini dibangun dengan Kotlin dan
Jetpack Compose, dan memakai arsitektur berlapis: Presentation (UI),
Domain, dan Data/DI. Tugas, blok jadwal, dan kategori disimpan di
database Room di ponsel (sumber kebenaran, jalan tanpa internet) dan
disinkronkan otomatis ke Supabase (login email lewat Supabase Auth).
Pengaturan aplikasi disimpan di SharedPreferences.

┌────────────────────────────────────────────────────────────────────────┐
│                        PRESENTATION / UI LAYER                         │
│  AppNavHost • MainShell • AppRoute • RadialDock • RadialMenu           │
│  SplashScreen • AuthScreen • TasksScreen • TaskDetailScreen            │
│  CalendarScreen • SettingsScreen • AddTaskCard • TaskFormSheet         │
│  CalendarFormSheet • ViewModels (Tasks, Calendar, Auth, Settings,      │
│  Shell)                                                                │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ consumes via Compose state
┌───────────────────────────────────▼────────────────────────────────────┐
│                             DOMAIN LAYER                               │
│  Models: Task, TimeBlock, Category, Priority, ReminderOption,          │
│          AppSettings                                                   │
│  Domain: Repositories, BoardFilter, AuthUseCases, SaveSettingsUseCase  │
└───────────────────────────────────▲────────────────────────────────────┘
                                    │ implemented by
┌───────────────────────────────────┴────────────────────────────────────┐
│                           DATA & DI LAYER                              │
│  AppContainer (Composition Root)                                       │
│  Room*Repository (EmobilizeDatabase) • SyncManager • SyncWorker        │
│  RemoteDataSource (Supabase Postgrest & Auth)                          │
│  ReminderScheduler & ReminderReceiver (AlarmManager)                   │
│  PreferencesAppSettingsRepository (SharedPreferences)                  │
└────────────────────────────────────────────────────────────────────────┘

Fitur utama:
1. Menu radial (RadialMenu, RadialDock)
   - Tombol persegi di tengah bawah: ketukan singkat pindah tab
     (Tasks/Calendar), tahan atau seret membuka kipas aksi melingkar
     dengan animasi pegas.
   - Empat aksi cepat: Add, Update, Edit, dan Delete (Update
     disembunyikan di tab Calendar).

2. Daftar dan detail tugas (TasksScreen, TaskDetailScreen)
   - Tugas dikelompokkan menjadi To-do, In Progress, dan Done.
   - Filter: Today, Upcoming, No date. Tiap tugas masuk tepat satu tab.
   - Prioritas High, Medium, Low, serta jadwal berupa deadline atau
     rentang waktu.
   - Layar detail dibuka dengan mengirim ID tugas lewat navigasi, dan
     menampilkan status, kategori, prioritas, jadwal, pengingat, serta
     estimasi.

3. Kalender (CalendarScreen, CalendarFormSheet)
   - Tampilan Month dan Week.
   - Panah bulan/tahun memindahkan grid dan agenda sekaligus.
   - Agenda harian sinkron dengan deadline tugas dan blok waktu. Event
     dan jadwal rutin (Regular Schedule) dibuat dan diedit lewat
     CalendarFormSheet.
   - Regular Schedule mendukung pengulangan hari dalam seminggu
     (daysOfWeek) dengan tanggal mulai dan tanggal berakhir opsional.

4. Pengingat dan notifikasi sistem (ReminderScheduler, ReminderReceiver)
   - Notifikasi sistem sungguhan: ReminderScheduler memasang alarm
     AlarmManager (setExactAndAllowWhileIdle) untuk tiap tugas dan blok
     yang punya pengingat, dan ReminderReceiver memasang ulang alarm
     setelah reboot lalu menampilkan notifikasi bergaya Departures
     (layout collapsed dan expanded). Tanpa FCM dan tanpa layanan latar.
   - Sakelar Push notifications ada di SettingsScreen bagian
     NOTIFICATIONS dan tersimpan di AppSettings.notificationsEnabled.
   - Izin POST_NOTIFICATIONS diminta di MainActivity dan saat sakelar
     dinyalakan; bila ditolak, bagian NOTIFICATIONS di SettingsScreen
     menampilkan peringatan dan tombol ALLOW IN SETTINGS ke pengaturan
     Android.

5. Form, keyboard, dan validasi (TaskDraft)
   - Login/Register (Supabase Auth, email dan password) memakai
     keyboard email dan password, dengan cek format email, field wajib,
     dan password minimal 6 karakter. Tombol Skip memakai aplikasi
     sebagai tamu (data hanya di ponsel).
   - Form tugas: judul wajib diisi (deskripsi opsional); field "Estimate
     (minutes)" memakai keyboard angka, hanya menerima bilangan bulat
     1-1440, dan boleh dikosongkan.
   - Event ditolak bila waktu selesai tidak setelah waktu mulai.
   - Regular Schedule mewajibkan minimal satu hari dipilih, waktu selesai
     setelah waktu mulai, serta tanggal selesai tidak sebelum tanggal
     mulai.
   - Pesan error tampil di bawah field dan penyimpanan diblokir sampai
     form valid.

6. Tema Material 3 kustom (gaya papan keberangkatan "Departures")
   - Skema warna terang (NeutralLight) dan gelap (NeutralDark) sendiri.
   - Tipografi Inter Tight (appStyle()) dan IBM Plex Mono (monoStyle(),
     untuk jam dan status).
   - Semua radius sudut 0 dp (ShadcnRadius bernilai 0).

7. Penyimpanan offline-first dan sinkronisasi
   - Room adalah sumber kebenaran; semua CRUD jalan tanpa internet dan
     baris yang berubah ditandai dirty. Hapus bersifat lunak
     (tombstone, deleted = true).
   - SyncManager menyinkronkan otomatis (setelah login, setelah
     perubahan lokal, saat jaringan kembali, dan percobaan ulang
     bertahap). Bila aplikasi sudah ditutup, SyncWorker (WorkManager)
     menjalankan sync begitu jaringan tersambung. Konflik:
     last-writer-wins per baris.
   - Tarik data bersifat delta menurut server_updated_at dengan paging
     keyset; tarik ulang penuh bila sync terakhir lebih dari 60 hari.
     Tombstone yang sudah tersinkron dihapus permanen setelah 60 hari.
   - Build rilis memakai R8 (minify dan shrink resources).


b. NAMA LENGKAP SELURUH ANGGOTA KELOMPOK

No  Nama Lengkap                   NIM          Peran
1   Louis Alexander Putra Andreas  00000117690  Lead Developer, UI & Navigation
2   Stevent Richardo Putra         00000119273  Domain & Settings Engineer
3   Jiro Nathan Lee                00000117431  Repository, Build & Data
4   Kurniawan                      00000114726  Design System, Components & QA


c. PEMBAGIAN TUGAS DAN SISTEM KERJA KELOMPOK

Pembagian tugas
Kode dibagi per area tanggung jawab, sehingga tiap anggota memegang
bagian aplikasi yang berbeda dan konflik saat penggabungan kode bisa
dihindari:
- Presentasi dan navigasi (Louis): AppNavHost, MainShell, AppRoute, menu
  radial, TasksScreen, CalendarScreen, dan ViewModel terkait.
- Logika domain dan pengaturan (Stevent): model domain, AuthUseCases,
  SaveSettingsUseCase, SettingsScreen, AppSettings, dan Category.
- Repositori, build, dan data (Jiro): repositori GitHub, alur branch
  Git, konfigurasi Gradle, CI, Room, SyncManager, SyncWorker, dan
  ReminderScheduler.
- Desain sistem, komponen, dan QA (Kurniawan): aset branding
  (EmobilizeLogo), komponen UI form dan notifikasi, pengecekan token
  tema, dan Compose Preview (EmobilizePreviews).

Sistem kerja
- Seluruh kode ada di satu repositori GitHub (Hzxon/Emobilize).
  Pengembangan berjalan di branch "task/..." yang digabung ke "main"
  lewat pull request.
- Single source of truth: data tugas dan jadwal ada di Room lewat
  repositori bersama dari AppContainer; tiap fitur punya ViewModel
  sendiri (TasksViewModel, CalendarViewModel, AuthViewModel, dan
  lainnya). Layar hanya membaca state dan mengirim aksi.
- Settings memakai draf di layar dan baru disimpan ke AppSettings saat
  tombol "Save Changes" ditekan.
- Setiap perubahan dicek dengan build dan tes unit tanpa error
  (.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest).
- Tampilan diperiksa dalam mode terang dan gelap lewat Compose Preview
  di Android Studio dan di emulator.


d. TUGAS / KONTRIBUSI SPESIFIK TIAP ANGGOTA

1. Louis Alexander Putra Andreas (Lead Developer, UI & Navigation)
   - Merancang navigasi aplikasi dengan NavHost (AppNavHost.kt,
     MainShell.kt, AppRoute.kt): layar Tasks dan Calendar serta dialog
     Settings, AddTask, dan EditTask.
   - Membangun daftar tugas (TasksScreen.kt, TasksViewModel.kt): filter
     waktu, pengelompokan status, dan seleksi tugas.
   - Membuat menu radial (RadialMenu.kt, RadialDock.kt) dengan animasi
     pegas, rotasi ikon, dan deteksi gestur sentuh.
   - Membuat form tambah tugas cepat (AddTaskCard.kt), edit tugas
     (TaskFormSheet.kt), form kalender (CalendarFormSheet.kt), dan
     layar detail tugas (TaskDetailScreen.kt).
   - Menyederhanakan kalender menjadi Month/Week dan menghubungkan panah
     bulan/tahun ke grid serta tanggal aktif.
   - Memindahkan sakelar push notification serta pemulihan izin
     notifikasi ke SettingsScreen.

2. Stevent Richardo Putra (Domain & Settings Engineer)
   - Membangun layar Settings (SettingsScreen.kt, SettingsViewModel.kt):
     tema System/Light/Dark, awal minggu kalender, kategori dan prioritas
     default, sakelar notifikasi, serta editor nama dan warna kategori.
   - Membangun use case domain (SaveSettingsUseCase.kt, AuthUseCases.kt)
     serta kontrak repositori (Repositories.kt) dan filter papan
     (BoardFilter.kt).
   - Menulis logika jadwal dan tugas (Task.kt, Calendar.kt): urutan
     deadline (deadlineRank), validasi rentang waktu (rangeIsValid),
     deteksi tugas terlewat (isOverdue), dan pengulangan jadwal rutin.

3. Jiro Nathan Lee (Repository, Build & Data)
   - Menyiapkan dan merapikan repositori GitHub, branch, dan .gitignore.
   - Mengonfigurasi Gradle (compileSdk 37, minSdk 28, Java 11) dan
     build otomatis CI (ci.yml).
   - Mengimplementasikan lapisan penyimpanan Room (EmobilizeDatabase.kt,
     LocalStore.kt, RoomRepositories.kt) di atas repositori in-memory
     (InMemoryTaskRepository.kt, InMemoryScheduleRepository.kt,
     InMemoryCategoryRepository.kt).
   - Mengimplementasikan sinkronisasi Supabase (SyncManager.kt,
     SyncMerge.kt, SyncWorker.kt, RemoteDataSource.kt) dan penjadwalan
     alarm pengingat (ReminderScheduler.kt, ReminderReceiver.kt).
   - Menambah validasi form (TaskDraft.kt) untuk field Estimate (minutes)
     dan waktu selesai Event.

4. Kurniawan (Design System, Components & QA)
   - Merancang identitas merek dan logo monogram "E" (EmobilizeLogo.kt,
     drawable logo light/dark, serta ikon launcher).
   - Menyusun layout notifikasi Departures collapsed dan expanded
     (notification_departure_collapsed.xml,
     notification_departure_expanded.xml) serta komponen form dan UI.
   - Memeriksa konsistensi token desain (Palette.kt, Type.kt,
     Metrics.kt, Shadcn.kt) dan menyusun @Preview untuk mode terang/gelap
     (EmobilizePreviews.kt).


e. MENJALANKAN DARI SOURCE CODE

Isi local.properties di root proyek. File ini tidak masuk git.

  sdk.dir=/path/ke/Android/sdk
  supabase.url=https://<project-ref>.supabase.co
  supabase.key=sb_publishable_...

- supabase.key adalah publishable key Supabase, bukan service_role
  key. Key ini aman dipasang di aplikasi karena row level security
  membatasi setiap baris ke pemiliknya, dan bisa di-revoke dari
  dashboard Supabase.
- Tanpa supabase.url dan supabase.key, aplikasi tetap jalan tetapi
  hanya offline: login gagal dengan pesan "Can't reach the server",
  dan tidak ada sinkronisasi. APK yang dikumpulkan harus di-build
  dengan kedua key ini terisi.
- Project Supabase baru: jalankan supabase/schema.sql di SQL editor.
  Project lama: jalankan file di supabase/migrations/ secara berurutan.
