# Arsitektur Emobilize (UAS)

Kondisi kode untuk UAS IF570. `PROJECT_REPORT.md` dan `README.txt` adalah laporan UTS yang sudah diperbarui mengikuti kode ini.

## Lapisan

```
UI (Compose, stateless)        feature/<x>/ui/*Screen.kt
   │ state turun, event naik
ViewModel                      feature/<x>/ui/*ViewModel.kt   satu StateFlow<UiState> per layar
   │
Repository (interface)         core/domain/Repositories.kt
   │
Repository (Room)              core/data/local/RoomRepositories.kt
   ├── Local data source       core/data/local/EmobilizeDatabase.kt, LocalStore.kt   (Room)
   └── Sync                    core/sync/SyncManager.kt
          └── Remote data source  core/data/remote/RemoteDataSource.kt          (Supabase Postgrest)
```

- Arah data satu arah: Screen memanggil fungsi ViewModel, ViewModel memanggil repository, repository mengubah state dan menulis ke Room, lalu state baru mengalir kembali ke layar lewat `StateFlow`.
- Satu `AppContainer` (`core/di`) membuat repository sekali. Tiap fitur membuat ViewModel-nya di `feature/<x>/di`.
- Baris Room (`TaskRow`, `BlockRow`, `CategoryRow`) juga menjadi bentuk JSON tabel Supabase (`@Serializable`, `@SerialName`). Kolom kedua sisi sama, jadi DTO terpisah hanya akan menjadi salinan (aturan `AGENTS.md`). Kolom `dirty` ditandai `@Transient` sehingga tidak pernah dikirim.

## Offline-first

- Room adalah satu-satunya sumber kebenaran. Repository memuat Room saat aplikasi dibuka, dan setiap perubahan ditulis ke Room. Layar tidak pernah membaca langsung dari Supabase.
- Semua CRUD (tugas, blok kalender, kategori) berjalan tanpa internet. Baris yang berubah ditandai `dirty = 1`; itulah antrean perubahan.
- Hapus bersifat lunak (`deleted = true`) agar penghapusan juga sampai ke perangkat lain.

### Kenapa layar membaca state di memori

Repository menyimpan salinan data di `StateFlow`. Salinan itu diisi dari Room saat aplikasi dibuka, dan setiap perubahan ditulis ke Room lewat antrean `LocalStore` (write-through). Room tetap sumber kebenaran: sync hanya membaca dan menulis Room, dan setelah setiap sync state di memori dibangun ulang dari Room (`reload()`).

- Layar tetap sinkron: swipe, form, dan Undo langsung terlihat tanpa menunggu tulis disk.
- Satu perubahan langsung terlihat di Tasks, Calendar, dan Reminders, karena semuanya membaca `StateFlow` yang sama.
- Aturan di `InMemory*Repository` (status tugas, kode kategori yang unik, kategori yang diganti di tugas dan blok) dipakai ulang dan sudah dites tanpa Android.

Alternatifnya, DAO mengembalikan `Flow<List<Row>>` dan layar mengamati Room langsung. Itu lebih ketat, tetapi setiap aksi menunggu tulis disk dan aturan di atas harus pindah ke query SQL.

Risiko: kalau tulisan ke Room gagal (misalnya disk penuh), error hanya dicatat di log, dan layar tetap menampilkan perubahan itu sampai sync berikutnya memuat ulang dari Room atau aplikasi dibuka ulang.

## Sinkronisasi otomatis

`SyncManager` menjalankan sync tanpa tombol manual:

1. setelah login atau sesi dipulihkan,
2. satu detik setelah rangkaian perubahan lokal (debounce),
3. saat jaringan kembali (`ConnectivityManager.registerDefaultNetworkCallback`), dan sekali lagi saat Android memastikan jaringan itu bisa mengakses internet (`NET_CAPABILITY_VALIDATED`), karena sync pertama bisa gagal selagi jaringan masih diperiksa,
4. setelah gagal, dicoba lagi 30 detik kemudian, lalu dua kali lipat sampai 8 menit, selama perangkat online,
5. setelah gagal, WorkManager juga mengantrekan `SyncWorker` dengan syarat jaringan tersambung, jadi perubahan offline tetap terkirim walaupun aplikasi sudah ditutup sebelum percobaan ulang.

Setiap sync (delta sync):

1. menarik hanya baris yang berubah di server sejak sync terakhir, per halaman 500 baris dengan keyset `(server_updated_at, id)` (`RemoteDataSource.fetchPages`). Cursor per tabel memakai `server_updated_at`, yang diisi trigger Postgres dengan jam server (`supabase/migrations/002_delta_sync_and_purge.sql`),
2. menyimpan salinan server yang lebih baru,
3. mendorong baris `dirty` yang masih lebih baru dengan `upsert` pada kunci `(user_id, id)`,
4. menghapus permanen tombstone lokal yang sudah tersinkron dan lebih tua dari 60 hari.

Jika sync terakhir lebih dari 60 hari lalu, atau akun di ponsel berganti, cursor direset dan sync menarik ulang seluruh tabel, sehingga tidak ada penghapusan yang terlewat.

### Strategi konflik

- **Last write wins per baris**, dibandingkan dengan `updated_at`. Hapus juga dihitung sebagai tulisan, jadi hapus yang lebih baru mengalahkan edit yang lebih lama, dan sebaliknya.
- **Tidak ada duplikat**: id dibuat di perangkat (`System.currentTimeMillis()`), dan push memakai `upsert` pada `(user_id, id)`. Sync yang diulang menulis baris yang sama, bukan baris baru.
- Keterbatasan: perbandingan konflik memakai `updated_at` dari jam perangkat, jadi jika jam dua ponsel berbeda jauh, ponsel dengan jam lebih maju akan menang. Jam server hanya dipakai untuk cursor, sehingga jam perangkat yang salah tidak membuat baris terlewat saat ditarik.

### Indikator status

Header Tasks dan Calendar menampilkan `SYNCED`, `n PENDING`, `SYNCING`, `OFFLINE`, atau `RETRY` (`MainShell.SyncBadge`). Settings menampilkan kalimat lengkapnya. Mode tamu tidak menampilkan indikator karena datanya tidak pernah keluar dari ponsel. Keluar akun saat sync gagal membuka dialog yang memperingatkan bahwa perubahan belum tersinkron akan dibuang.

## Database online

Supabase (Postgres + Auth). Skema dan aturan akses ada di `supabase/schema.sql`: row level security membatasi setiap baris ke `auth.uid()`. `supabase/migrations/003_harden_sync_functions.sql` mengunci `search_path` fungsi trigger, mencabut hak `delete` dari `authenticated` (aplikasi hanya menulis tombstone), dan menjadwalkan purge tombstone 60 hari lewat `pg_cron`. Aplikasi hanya memakai publishable key dari `local.properties` (tidak masuk git).

## Fitur native: pengingat

`ReminderScheduler` memasang alarm exact (`AlarmManager.setExactAndAllowWhileIdle`) untuk setiap tugas dan blok yang punya pengingat, dan `ReminderReceiver` memasang ulang alarm setelah reboot lalu menampilkan notifikasi.

- Izin `POST_NOTIFICATIONS` diminta saat aplikasi dibuka dan saat notifikasi dinyalakan di Settings. Jika ditolak, muncul toast, dan layar Reminders menampilkan peringatan dengan tombol ke pengaturan Android.
- Baterai: alarm dipasang ulang hanya untuk pengingat yang berubah, dan tidak ada layanan latar yang terus berjalan.
- Android 12 tanpa izin exact alarm memakai alarm biasa yang bisa sedikit terlambat.
