# Emobilize — Mobile Task & Schedule Management

> Laporan UTS, diperbarui mengikuti kode saat ini (Room, Supabase, sync otomatis, pengingat sistem). Rincian arsitektur dan sinkronisasi ada di `ARCHITECTURE.md`.
## Comprehensive Project Report & Architecture Analysis

> Deskripsi fitur di bawah mengikuti cabang `main`.

---

## a. Brief Description of the App

**Emobilize** adalah aplikasi manajemen tugas (*task management*) dan penjadwalan produktivitas harian (*calendar & schedule blocking*) modern untuk platform Android. Aplikasi ini dibangun secara murni menggunakan **Kotlin** dan **Jetpack Compose** dengan menerapkan prinsip **Clean Layered Architecture** (Presentation, Domain, dan Data/DI). Data tugas, jadwal, dan kategori disimpan di **Room** (sumber kebenaran, jalan offline) dan disinkronkan otomatis ke **Supabase** (login email lewat Supabase Auth).

```
┌────────────────────────────────────────────────────────────────────────┐
│                        PRESENTATION / UI LAYER                         │
│  EmobilizeApp (NavHost / AppRoute) • RadialDock • RadialMenu           │
│  SplashScreen • AuthScreen • TasksScreen • TaskDetailScreen            │
│  CalendarScreen • SettingsScreen • ReminderScreen                      │
│  ExpandableReminderCard • AddTaskCard • TaskFormSheet                  │
│  TasksViewModel • AuthViewModel                                        │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ consumes via Compose state
┌───────────────────────────────────▼────────────────────────────────────┐
│                             DOMAIN LAYER                               │
│  Models: Task, Calendar, TimeBlock, Category, Priority, ReminderOption │
│          AppSettings (termasuk notificationsEnabled)                   │
│  UseCases: Task, Schedule, Auth, Category & Settings                   │
└───────────────────────────────────▲────────────────────────────────────┘
                                    │ implemented by
┌───────────────────────────────────┴────────────────────────────────────┐
│                           DATA & DI LAYER                              │
│  AppContainer (Composition Root)                                       │
│  Room*Repository (Room) • SyncManager • RemoteDataSource (Supabase)    │
│  ReminderScheduler (AlarmManager)                                      │
│  PreferencesAppSettingsRepository (SharedPreferences)                  │
└────────────────────────────────────────────────────────────────────────┘
```

### Fitur & Karakteristik Utama:
1. **Interactive Radial Menu & Dock (`RadialMenu`, `RadialDock`)**:
   - Sistem navigasi melingkar (*radial action fan*) berbasis gestur dengan fisika pegas (*spring physics animation*).
   - Ketukan singkat pada tombol memindahkan tab (Tasks/Calendar); kipas dibuka dengan tahan atau seret.
   - Memungkinkan akses cepat 4 aksi: *Add*, *Update*, *Edit*, dan *Delete* (*Update* disembunyikan di tab Calendar).
2. **Task Management & Detail Screen (`TasksScreen`, `TaskDetailScreen`)**:
   - Papan bergaya keberangkatan (*Departures*) dengan urutan status 3 tingkat: **To-do**, **In Progress** (BOARDING), dan **Done** (DEPARTED).
   - Filter: *Today*, *Upcoming*, *No date*. Tiap tugas masuk tepat satu tab.
   - Tingkat prioritas (*High*, *Medium*, *Low*) dan penetapan rentang jadwal (*DateRange*).
   - Layar detail berbentuk tiket dengan status, kategori, prioritas, jadwal, pengingat, dan estimasi.
3. **Calendar & Schedule Blocking (`CalendarScreen`)**:
   - Header hanya menawarkan **Month** dan **Week**. Nilai tersimpan `CalView.Day` ditampilkan sebagai Week.
   - Panah bulan dan tahun di atas menggeser `YearMonth` sekaligus tanggal aktif, sehingga grid dan agenda di bawah ikut berpindah.
   - Tampilan agenda harian tetap sinkron dengan deadline tugas dan blok waktu. Acara (*Event*) dibuka lewat form kalender, bukan form tugas.
4. **Pengingat (`ReminderScreen`, `ExpandableReminderCard`, `ReminderScheduler`)**:
   - Lonceng di header membuka rute `reminders`. Judul layar adalah **"Reminders"**.
   - Kartu dapat diperluas (*expand/collapse*), memuat logo monogram "E", nama tugas, dan label jatuh tempo. Tugas selesai disembunyikan.
   - **Skema Warna Status Waktu**:
     - 🟡 **Kuning / Amber** (`palette.prioMedium`): pengingat masih berjalan (`"Due in 30 mins • 04:00 PM"`).
     - 🔴 **Merah** (`palette.prioHigh`): batas waktu terlewat (`"Deadline passed • 02:00 PM"`).
   - Aksi di kartu: *Mark as done* mengubah status tugas menjadi Done; *Reschedule* membuka editor tugas atau kalender.
   - Switch **Push notifications** ada di Settings, bagian NOTIFICATIONS, dan tersimpan di `AppSettings.notificationsEnabled` lewat SharedPreferences. Perubahan berlaku setelah **Save Changes**. Saat mati, layar pengingat menampilkan "Notifications are off. Turn them on to preview reminders."
   - Notifikasi sistem sungguhan: `ReminderScheduler` memasang alarm exact (`AlarmManager.setExactAndAllowWhileIdle`) untuk tiap tugas dan blok yang punya pengingat, dan `ReminderReceiver` memasang ulang alarm setelah reboot lalu menampilkan notifikasi. Izin `POST_NOTIFICATIONS` diminta; bila ditolak, layar pengingat menampilkan peringatan dengan tombol ke pengaturan Android. Tanpa FCM dan tanpa layanan latar.
5. **Form, keyboard, dan validasi**:
   - Auth (Supabase Auth, email dan password) memakai `KeyboardType.Email` dan `KeyboardType.Password`, dengan cek format email, field wajib, dan password minimal 6 karakter. Tombol *Skip* memakai aplikasi sebagai tamu (data hanya di ponsel).
   - Form tugas punya **Estimate (minutes)** dengan `KeyboardType.Number`. Kosong diizinkan; selain angka ditolak; nilai di luar 1–1440 ditolak dan submit diblokir.
   - Event menolak penyimpanan bila waktu selesai tidak setelah waktu mulai.
6. **Standardized Design System (Shadcn + Departures)**:
   - Token palet `NeutralLight` dan `NeutralDark` dari registry `@shadcn/theme-neutral`.
   - Tipografi **Inter Tight** melalui fungsi `appStyle()`, dan **IBM Plex Mono** melalui `monoStyle()` untuk jam dan status.
   - Semua radius sudut 0 dp (`ShadcnRadius` bernilai 0).
7. **Offline-first dan sinkronisasi (`RoomRepositories`, `SyncManager`, `RemoteDataSource`)**:
   - Room adalah sumber kebenaran; semua CRUD berjalan tanpa internet dan baris yang berubah ditandai `dirty`. Hapus bersifat lunak (*tombstone*, `deleted = true`).
   - `SyncManager` menyinkronkan otomatis: setelah login, setelah perubahan lokal, saat jaringan kembali, dan percobaan ulang bertahap. Konflik: *last-writer-wins* per baris menurut `updated_at`.
   - Tarik data bersifat delta menurut `server_updated_at` dengan *keyset paging*; tarik ulang penuh bila sync terakhir lebih dari 60 hari. Tombstone yang sudah tersinkron dihapus permanen setelah 60 hari.
   - Build rilis memakai R8 (`isMinifyEnabled` dan `isShrinkResources`).

---

## b. Full Names of All Group Members

Kelompok pengembang terdiri dari **4 orang anggota**:

| No | Nama Lengkap | NIM | Identitas / Akun Git | Peran Utama dalam Tim |
|:--:|---|---|---|---|
| 1 | **Louis Alexander Putra Andreas** | 00000117690 | `LouisAlexanderAndreas` (`louwisa18@gmail.com`) | **Lead Developer / UI & Navigation Architect** |
| 2 | **Stevent Richardo Putra** | 00000119273 | `sterep05` (`steventrichardo020318@gmail.com`) | **Domain & Settings Engineer** |
| 3 | **Jiro Nathan Lee** | 00000117431 | `Hzxon` (`nathanlee912007@gmail.com`) | **Repository & Environment Specialist / DevOps** |
| 4 | **Kurniawan** | 00000114726 | — | **QA & Design System / Component Specialist** |

---

## c. Explanation of How Tasks Were Divided and the Group's Working System

### 1. Metode Pembagian Tugas (*Separation of Concerns*)
Basis kode dibagi menjadi domain tanggung jawab terisolasi untuk menghindari konflik penggabungan kode (*merge conflicts*):

- **Arsitektur Presentasi & Navigasi (Louis Alexander Putra Andreas)**:
  - Mengelola shell navigasi tingkat atas (`EmobilizeApp`, `AppRoute`, `NavHost`), menu radial gestural (`RadialDock`, `RadialMenu`), serta orkestrator state tampilan (`TasksScreen`, `TasksViewModel`).
- **Logika Bisnis & Pengaturan Sistem (Stevent Richardo Putra)**:
  - Mengelola model domain, use case transaksi tugas dan jadwal, serta fitur kustomisasi sistem (`SettingsScreen`, `AppSettings`, `Category`).
- **Manajemen Repositori & Infrastruktur Build (Jiro Nathan Lee)**:
  - Mengelola repository GitHub (`Hzxon/Emobilize`), alur percabangan Git, konfigurasi Gradle Android SDK 37, dependensi linting/CI, serta repositori data (`InMemoryTaskRepository`, `InMemoryScheduleRepository`, kini lapisan state di atas Room).
- **Komponen UI, Desain Sistem & QA (Kurniawan)**:
  - Mengelola aset branding (vektor logo monogram "E"), komponen kartu pengingat notifikasi (`ExpandableReminderCard`), verifikasi token tema, dan penyusunan katalog pratinjau (`Previews.kt`).

### 2. Sistem Kerja Kelompok (*Working System*)
- **Branching Strategy**: Menggunakan model *feature branch* (`task/...`) yang digabung ke `main` lewat pull request di repositori GitHub upstream.
- **Single Source of Truth (SSOT)**:
  - Tugas, jadwal, dan kategori hidup di Room lewat repositori bersama dari `AppContainer`; tiap fitur punya ViewModel sendiri (`TasksViewModel`, `CalendarViewModel`, `AuthViewModel`, dan lainnya).
  - Settings memakai draf di layar dan baru menulis `AppSettings` saat **Save Changes**, termasuk sakelar notifikasi.
  - Preferensi aplikasi hidup di SharedPreferences. Data lokal bertahan setelah proses ditutup dan disinkronkan ke Supabase saat login.
- **Quality Assurance & Verification**:
  - Setiap perubahan divalidasi melalui kompilasi dan tes unit tanpa error (`.\gradlew :app:compileDebugKotlin :app:testDebugUnitTest`).
  - Pratinjau multi-tema (Light/Dark, Collapsed/Expanded) diuji visual melalui Android Studio Compose Preview (`@Preview`).

---

## d. Specific Task/Contribution of Each Individual Member

### 1. Louis Alexander Putra Andreas (Lead Developer / UI & Navigation Architect)
- **Central Navigation Architecture**: Merancang dan menerapkan `NavHost` berbasis Jetpack Compose Navigation (`AppRoute.kt`), mengintegrasikan rute layar utama (`Tasks`, `Calendar`) dan overlay dialog (`Settings`, `AddTask`, `EditTask`).
- **Core Task Management (`TasksScreen.kt` & `TasksViewModel.kt`)**: Membangun antarmuka daftar tugas dengan filter waktu (*Today, Tomorrow, Later*), pengelompokan status (*To-do, Progress, Done*), dan manajemen seleksi tugas.
- **Physics-based Radial Menu (`RadialMenu.kt`, `RadialDock.kt`)**: Mengimplementasikan menu aksi radial melingkar dengan animasi pegas dinamis (*spring physics*), transisi rotasi ikon, dan deteksi gestur sentuh.
- **Task Detail & Form Interfaces (`TaskDetailScreen.kt`, `AddTaskCard.kt`)**: Merancang form pembuatan tugas cepat dan layar detail tugas terstruktur dengan kontrol segmentasi status dan deadline countdown.
- **Reminder route (`ReminderScreen.kt`)**: Menampilkan kartu pengingat dari lonceng header, dengan judul **Reminders**.
- **Calendar Month/Week (`CalendarScreen.kt`)**: Menghapus pilihan Day dari header dan mengikat panah bulan/tahun ke grid serta tanggal aktif.
- **Settings switch**: Memindahkan sakelar push notification dari layar pengingat ke Settings dan mengikatnya ke `appSettings.notificationsEnabled`.

### 2. Stevent Richardo Putra (Domain & Settings Engineer)
- **Settings Screen & Category Editor (`SettingsScreen.kt`)**: Membangun antarmuka pengaturan preferensi aplikasi (opsi tema System/Light/Dark, awal hari kalender Week/Month) serta editor palet warna dan nama kategori (*Study, Work, Health, Personal, University*). Bagian NOTIFICATIONS sekarang menyimpan sakelar push notification bersama preferensi lain.
- **Domain Use Cases (`TaskUseCases.kt`, `ScheduleUseCases.kt`)**: Membangun lapisan use case untuk operasi data terisolasi (`GetTasksUseCase`, `AddTaskUseCase`, `UpdateTaskUseCase`, `DeleteTaskUseCase`, `SetTaskStatusUseCase`, `PlaceTimeBlockUseCase`, `DeleteTimeBlockUseCase`).
- **Schedule Calculation & Validation**: Mengembangkan algoritma kalkulasi rank deadline (`deadlineRank()`), logika validasi rentang waktu (`rangeIsValid()`), dan deteksi tugas terlewat (`isOverdue()`).

### 3. Jiro Nathan Lee (Repository & Environment Specialist / DevOps)
- **Git Repository & Branch Management**: Menyiapkan dan merapikan repositori GitHub (`Hzxon/Emobilize`), membersihkan redundansi konfigurasi `.gitignore`, dan menjaga kebersihan riwayat commit tim.
- **Build Environment & Gradle Engineering**: Mengonfigurasi modul Gradle Android (`compileSdk 37`, `minSdk 28`, Java 11), memastikan kompatibilitas plugin Kotlin, dan mengonfigurasi skrip automasi pengujian build (`ci.yml`).
- **Data Repositories (`InMemoryTaskRepository.kt`, `InMemoryScheduleRepository.kt`)**: Mengimplementasikan abstraksi repositori thread-safe berbasis `StateFlow` untuk data tugas dan jadwal agenda, kini dipakai sebagai lapisan state di atas Room (`RoomRepositories.kt`). Data contoh (`SampleData.kt`) hanya dipakai tes.
- **Midterm sample and form rules**: Menambah field estimasi menit, data sampel yang lebih lengkap, lalu menghapus `ReminderOption` bawaan agar kartu tugas dan blok kalender tidak menampilkan label pengingat saat pertama dibuka. Tap pada tab yang tersembunyi juga dihentikan.

### 4. Kurniawan (QA & Design System / Component Specialist)
- **Interactive Notification Reminder Card (`ExpandableReminderCard.kt`)**: Mengembangkan komponen kartu pengingat notifikasi interaktif yang dapat di-expand/collapse dengan informasi deadline, countdown, tombol aksi instan (*Mark as done*, *Reschedule*), dan diferensiasi status warna (kuning untuk pengingat aktif, merah untuk deadline terlewat).
- **Brand Identity & Vector Assets**: Merancang aset vektor monogram logo "E" modern (`ic_emobilize_logo.xml`) dan mengintegrasikannya ke ikon launcher aplikasi (`ic_launcher_foreground.xml`) serta layar splash (`SplashScreen.kt`).
- **Design System Audit & Visual QA (`Previews.kt`, `DESIGN.md`)**: Memastikan kepatuhan token desain Shadcn (warna netral, Inter Tight typography via `appStyle()`, dan `ShadcnRadius`), serta menyusun kumpulan `@Preview` multi-konfigurasi untuk validasi UI instan di Android Studio.

---
*Dokumen ini diperbarui pada 10 Desember 2026 dari kondisi cabang `main`.*
