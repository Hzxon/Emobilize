package ayodong.emobilize.core.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

// One row type per table, shared by Room and the Supabase tables of the same name (see
// supabase/schema.sql). A delete keeps the row with deleted = true so it can reach other devices.
// dirty marks a row changed on this phone and not yet pushed; it is never sent to the server.

interface SyncedRow {
    val id: Long
    val updatedAt: Long
    val serverUpdatedAt: Long
    val deleted: Boolean
    val dirty: Boolean
}

@Serializable
@Entity(
    tableName = "tasks",
    indices = [Index("deleted"), Index("dirty"), Index("updatedAt")],
)
data class TaskRow(
    @PrimaryKey override val id: Long,
    val name: String,
    @SerialName("category_id") val categoryId: Long?,
    val date: String?,
    val time: String?,
    val priority: String?,
    @SerialName("range_start_date") val rangeStartDate: String?,
    @SerialName("range_start_time") val rangeStartTime: String?,
    @SerialName("range_end_date") val rangeEndDate: String?,
    @SerialName("range_end_time") val rangeEndTime: String?,
    @SerialName("event_type") val eventType: String,
    @SerialName("event_end_time") val eventEndTime: String?,
    val reminder: String,
    val description: String,
    @SerialName("estimate_minutes") val estimateMinutes: Int?,
    val status: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @ColumnInfo(defaultValue = "0")
    @SerialName("server_updated_at")
    override val serverUpdatedAt: Long = 0L,
    override val deleted: Boolean = false,
    @Transient override val dirty: Boolean = true,
) : SyncedRow

@Serializable
@Entity(
    tableName = "blocks",
    indices = [Index("deleted"), Index("dirty"), Index("updatedAt")],
)
data class BlockRow(
    @PrimaryKey override val id: Long,
    val date: String,
    val title: String,
    @SerialName("start_hour") val start: Float,
    @SerialName("end_hour") val end: Float,
    @SerialName("category_id") val categoryId: Long,
    val reminder: String,
    @ColumnInfo(defaultValue = "")
    @SerialName("days_of_week")
    val daysOfWeek: String = "",
    @SerialName("end_date")
    val endDate: String? = null,
    @SerialName("updated_at") override val updatedAt: Long,
    @ColumnInfo(defaultValue = "0")
    @SerialName("server_updated_at")
    override val serverUpdatedAt: Long = 0L,
    override val deleted: Boolean = false,
    @Transient override val dirty: Boolean = true,
) : SyncedRow

@Serializable
@Entity(
    tableName = "categories",
    indices = [Index("deleted"), Index("dirty"), Index("updatedAt")],
)
data class CategoryRow(
    @PrimaryKey override val id: Long,
    val name: String,
    val color: Int,
    val code: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @ColumnInfo(defaultValue = "0")
    @SerialName("server_updated_at")
    override val serverUpdatedAt: Long = 0L,
    override val deleted: Boolean = false,
    @Transient override val dirty: Boolean = true,
) : SyncedRow

@Dao
interface RowDao {
    @Query("SELECT * FROM tasks")
    suspend fun tasks(): List<TaskRow>

    @Query("SELECT * FROM blocks")
    suspend fun blocks(): List<BlockRow>

    @Query("SELECT * FROM categories")
    suspend fun categories(): List<CategoryRow>

    @Query("SELECT * FROM tasks WHERE deleted = 0")
    suspend fun liveTasks(): List<TaskRow>

    @Query("SELECT * FROM blocks WHERE deleted = 0")
    suspend fun liveBlocks(): List<BlockRow>

    @Query("SELECT * FROM categories WHERE deleted = 0 ORDER BY id ASC")
    suspend fun liveCategories(): List<CategoryRow>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Query("SELECT * FROM tasks WHERE dirty = 1")
    suspend fun dirtyTasks(): List<TaskRow>

    @Query("SELECT * FROM blocks WHERE dirty = 1")
    suspend fun dirtyBlocks(): List<BlockRow>

    @Query("SELECT * FROM categories WHERE dirty = 1")
    suspend fun dirtyCategories(): List<CategoryRow>

    @Query("SELECT * FROM tasks WHERE id IN (:ids)")
    suspend fun tasksByIds(ids: List<Long>): List<TaskRow>

    @Query("SELECT * FROM blocks WHERE id IN (:ids)")
    suspend fun blocksByIds(ids: List<Long>): List<BlockRow>

    @Query("SELECT * FROM categories WHERE id IN (:ids)")
    suspend fun categoriesByIds(ids: List<Long>): List<CategoryRow>

    @Query("DELETE FROM tasks WHERE dirty = 0")
    suspend fun clearCleanTasks()

    @Query("DELETE FROM tasks WHERE dirty = 0 AND id NOT IN (:keepIds)")
    suspend fun pruneCleanTasksNotIn(keepIds: List<Long>)

    @Query("DELETE FROM blocks WHERE dirty = 0")
    suspend fun clearCleanBlocks()

    @Query("DELETE FROM blocks WHERE dirty = 0 AND id NOT IN (:keepIds)")
    suspend fun pruneCleanBlocksNotIn(keepIds: List<Long>)

    @Query("DELETE FROM categories WHERE dirty = 0")
    suspend fun clearCleanCategories()

    @Query("DELETE FROM categories WHERE dirty = 0 AND id NOT IN (:keepIds)")
    suspend fun pruneCleanCategoriesNotIn(keepIds: List<Long>)

    @Query("DELETE FROM tasks WHERE deleted = 1 AND dirty = 0 AND updatedAt < :cutoff")
    suspend fun purgeTasks(cutoff: Long): Int

    @Query("DELETE FROM blocks WHERE deleted = 1 AND dirty = 0 AND updatedAt < :cutoff")
    suspend fun purgeBlocks(cutoff: Long): Int

    @Query("DELETE FROM categories WHERE deleted = 1 AND dirty = 0 AND updatedAt < :cutoff")
    suspend fun purgeCategories(cutoff: Long): Int

    @Transaction
    suspend fun purgeOldTombstones(cutoff: Long) {
        purgeTasks(cutoff)
        purgeBlocks(cutoff)
        purgeCategories(cutoff)
    }
    @Query(
        "SELECT (SELECT COUNT(*) FROM tasks WHERE dirty = 1) + (SELECT COUNT(*) FROM blocks WHERE dirty = 1)" +
            " + (SELECT COUNT(*) FROM categories WHERE dirty = 1)",
    )
    fun pendingCount(): Flow<Int>

    @Upsert
    suspend fun saveTasks(rows: List<TaskRow>)

    @Upsert
    suspend fun saveBlocks(rows: List<BlockRow>)

    @Upsert
    suspend fun saveCategories(rows: List<CategoryRow>)

    @Query("UPDATE tasks SET deleted = 1, dirty = 1, updatedAt = :at WHERE id = :id")
    suspend fun deleteTask(id: Long, at: Long)

    @Query("UPDATE blocks SET deleted = 1, dirty = 1, updatedAt = :at WHERE id = :id")
    suspend fun deleteBlock(id: Long, at: Long)

    @Query("UPDATE categories SET deleted = 1, dirty = 1, updatedAt = :at WHERE id = :id")
    suspend fun deleteCategory(id: Long, at: Long)

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM blocks")
    suspend fun clearBlocks()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Transaction
    suspend fun clearAll() {
        clearTasks()
        clearBlocks()
        clearCategories()
    }
}

@Database(entities = [TaskRow::class, BlockRow::class, CategoryRow::class], version = 3)
abstract class EmobilizeDatabase : RoomDatabase() {
    abstract fun rows(): RowDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (table in listOf("tasks", "blocks", "categories")) {
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `serverUpdatedAt` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_${table}_deleted` ON `$table` (`deleted`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_${table}_dirty` ON `$table` (`dirty`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_${table}_updatedAt` ON `$table` (`updatedAt`)")
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `blocks` ADD COLUMN `daysOfWeek` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `blocks` ADD COLUMN `endDate` TEXT")
            }
        }

        fun open(context: Context): EmobilizeDatabase =
            Room.databaseBuilder(context, EmobilizeDatabase::class.java, "emobilize.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
