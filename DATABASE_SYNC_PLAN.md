# Rencana Peningkatan Database & Sinkronisasi Emobilize

Dokumen ini merangkum hasil evaluasi mekanisme database dan sinkronisasi saat ini, serta rencana peningkatan bertahap sesuai *best practice* arsitektur *offline-first* (Room + Supabase).

---

## 1. Ringkasan Evaluasi Database Saat Ini

Emobilize menggunakan arsitektur **offline-first** dengan **Room (SQLite lokal)** sebagai *source of truth* dan **Supabase** untuk *cloud sync*:

- **Skema Lokal & Cloud**: [EmobilizeDatabase.kt](file:///c:/Users/ASUS/Emobilize/app/src/main/java/ayodong/emobilize/core/data/local/EmobilizeDatabase.kt) mendefinisikan `TaskRow`, `BlockRow`, dan `CategoryRow` yang mengimplementasikan `SyncedRow` (`id`, `updatedAt`, `dirty`) serta kolom `deleted: Boolean = false`, selaras dengan [schema.sql](file:///c:/Users/ASUS/Emobilize/supabase/schema.sql).
- **Antrean Tulis Serial**: [RoomRepositories.kt](file:///c:/Users/ASUS/Emobilize/app/src/main/java/ayodong/emobilize/core/data/local/RoomRepositories.kt) memperbarui state *in-memory* secara langsung agar UI responsif, lalu mengantrekan penulisan Room secara berurutan ke [LocalStore.kt](file:///c:/Users/ASUS/Emobilize/app/src/main/java/ayodong/emobilize/core/data/local/LocalStore.kt) di bawah `Mutex`.
- **Sinkronisasi Dua Arah**: [SyncManager.kt](file:///c:/Users/ASUS/Emobilize/app/src/main/java/ayodong/emobilize/core/sync/SyncManager.kt) menjalankan *Last-Write-Wins* berdasarkan `updatedAt` (debounce 1 detik setelah write, saat login, dan saat koneksi kembali).
- **Penilaian Operasi Delete**: Implementasi *delete* sebenarnya **sudah ada**, menggunakan **Soft Delete (Tombstone)** (`deleted = 1, dirty = 1, updatedAt = :at`), bukan `DELETE FROM ...`. Hard delete langsung pada operasi hapus harian **tidak diperlukan** dan justru harus dihindari selama sinkronisasi *multi-device* digunakan.

---

## 2. Yang Dipertahankan (Sudah Sesuai *Best Practice*)

1. **Soft Delete (Tombstone) pada Operasi Harian**
   - `RowDao.deleteTask`, `deleteBlock`, dan `deleteCategory` menandai baris dengan `deleted = 1, dirty = 1, updatedAt = :at`.
   - Wajib dipertahankan agar sinyal penghapusan dapat tersebar ke perangkat lain yang sedang *offline* (mencegah *zombie row*), sekaligus menjaga fitur Undo ([TasksViewModel.kt](file:///c:/Users/ASUS/Emobilize/app/src/main/java/ayodong/emobilize/feature/tasks/ui/TasksViewModel.kt)) tetap bersih melalui `tasks.add(task)` (`@Upsert` dengan `deleted = false`).
2. **Tanpa Grant `DELETE` di Supabase**
   - Role `authenticated` pada [schema.sql](file:///c:/Users/ASUS/Emobilize/supabase/schema.sql) hanya diberi izin `SELECT, INSERT, UPDATE` untuk mencegah penghapusan permanen yang tidak disengaja dari sisi klien.
3. **Hard Delete Lokal Hanya Saat Sign Out**
   - `RowDao.clearAll()` dipanggil oleh `SyncManager.signOut()` setelah seluruh perubahan lokal berhasil di-push, agar perangkat bersih untuk akun berikutnya.
4. **Hard Delete Server Hanya Saat Penghapusan Akun**
   - Penghapusan user pada `auth.users` di Supabase otomatis membersihkan seluruh data terkait lewat `ON DELETE CASCADE`.

---

## 3. Rencana Peningkatan Bertahap

### Fase 1 (Prioritas 1) — Pisahkan Query UI & Sync + Index di Room

Saat ini `RowDao` memuat seluruh baris (termasuk yang `deleted = 1`) dan memfilternya di lapisan Kotlin (`filterNot { it.deleted }`), serta belum mendefinisikan index pada kolom status/sync.

- **File terdampak**:
  - `app/src/main/java/ayodong/emobilize/core/data/local/EmobilizeDatabase.kt`
  - `app/src/main/java/ayodong/emobilize/core/data/local/RoomRepositories.kt`
  - `app/src/main/java/ayodong/emobilize/core/sync/SyncManager.kt`
- **Langkah**:
  1. Tambahkan query DAO terpisah untuk UI (`WHERE deleted = 0`) agar repository tidak perlu memuat tombstone saat *load* dan `reload()`.
  2. Tambahkan query DAO khusus untuk *push sync* (`WHERE dirty = 1`) agar `SyncManager` tidak perlu memindai seluruh tabel lokal.
  3. Tambahkan `@Entity(indices = [...])` pada kolom `deleted`, `dirty`, dan `updatedAt` di `TaskRow`, `BlockRow`, dan `CategoryRow`.
  4. Naikkan versi `EmobilizeDatabase` (v1 → v2) dengan `Migration(1, 2)` eksplisit untuk membuat index tersebut tanpa menghapus data lokal pengguna.

### Fase 2 (Prioritas 2) — Incremental (Delta) Sync & Mitigasi *Clock Skew*

Saat ini `SyncManager.merge()` menarik seluruh baris tabel dari Supabase (`select()` tanpa filter) setiap kali sync dipicu, dan `updatedAt` bergantung pada jam lokal perangkat (`System.currentTimeMillis()`).

- **File terdampak**:
  - `supabase/schema.sql`
  - `app/src/main/java/ayodong/emobilize/core/sync/SyncManager.kt`
- **Langkah**:
  1. Simpan *watermark/cursor* `lastSyncedAt` per tabel atau per akun secara lokal (wajib di-reset saat `SyncManager.signOut()`).
  2. Ubah fase *pull* menjadi *delta pull*: hanya tarik baris dengan `updated_at > lastSyncedAt` (tetap sertakan baris `deleted = true` agar penghapusan terpropagasi).
  3. Ubah fase *push* untuk hanya mengirim baris dari query `WHERE dirty = 1`.
  4. Tambahkan *server-side timestamp* (trigger Postgres pada `updated_at` / kolom `server_updated_at` di Supabase) sebagai acuan cursor *delta pull* guna memitigasi perbedaan jam antar-perangkat (*clock skew*).

### Fase 3 (Prioritas 3) — *Periodic Tombstone Purge* (*Garbage Collection*)

Jika aplikasi digunakan dalam jangka panjang (tahunan), baris *tombstone* (`deleted = true`) akan menumpuk jika tidak pernah dibersihkan.

- **File terdampak**:
  - `supabase/schema.sql`
  - `app/src/main/java/ayodong/emobilize/core/data/local/EmobilizeDatabase.kt`
  - `app/src/main/java/ayodong/emobilize/core/sync/SyncManager.kt`
- **Langkah**:
  1. **Server (Supabase)**: jadwalkan *job* berkala (mis. `pg_cron`) untuk melakukan hard delete permanen pada baris dengan `deleted = true` yang usianya melewati jendela retensi (mis. 30–90 hari).
  2. **Lokal (Room)**: tambahkan query pembersihan berkala: `DELETE FROM <table> WHERE deleted = 1 AND dirty = 0 AND updatedAt < :cutoff`.
  3. **Fallback perangkat offline lama**: jika `lastSyncedAt` perangkat lebih tua daripada jendela retensi server, paksa *full resync* (tarik ulang seluruh data aktif `deleted = false` dan ganti/rekonsiliasi state lokal) agar tidak ada data "hantu" (*zombie row*).
  4. *(Opsional)* Pertimbangkan mengganti atau melengkapi `deleted: Boolean` dengan `deleted_at: Long?` apabila diperlukan audit waktu penghapusan secara eksplisit.

---

## 4. Catatan Koordinasi (`AGENTS.md`)

- Seluruh perubahan pada rencana ini berada di area *hotspot* (`core/data/local/`, `core/sync/`, dan `supabase/schema.sql`).
- Sesuai aturan di [AGENTS.md](file:///c:/Users/ASUS/Emobilize/AGENTS.md), perubahan pada `core/` harus dikerjakan melalui pemilik `core/` dalam PR kecil yang di-merge lebih dulu, dan migrasi skema database harus dikerjakan berurutan (tidak paralel).

---

## 5. Verifikasi Saat Implementasi Nanti

Setelah setiap fase diimplementasikan, lakukan verifikasi berikut:

1. Kompilasi dan unit test:
   ```powershell
   .\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest
   ```
2. Uji migrasi skema Room (v1 → v2 dan seterusnya) agar data pengguna eksisting tidak hilang.
3. Uji skenario *offline/online* multi-perangkat: hapus item saat *offline*, sinkronisasi saat kembali *online*, Undo hapus, serta *sign out* lalu *sign in* kembali.
