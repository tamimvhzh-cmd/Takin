package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "shared_links",
    indices = [Index(value = ["token"], unique = true)]
)
data class SharedLinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val token: String,
    val displayTitle: String,
    val originalFileName: String,
    val category: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sourceUri: String?,
    val cachedFilePath: String?,
    val packageName: String? = null,
    val versionName: String? = null,
    val publicUrl: String? = null,
    val hostProvider: String? = null,
    val isCloudLink: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null,
    val maxDownloads: Int? = null,
    val downloadCount: Int = 0,
    val bytesServed: Long = 0L,
    val isPinned: Boolean = false,
    val isPaused: Boolean = false,
    val lastDownloadedAt: Long? = null
) {
    fun fileCategory(): FileCategory = runCatching { FileCategory.valueOf(category) }.getOrDefault(FileCategory.OTHER)
}

@Entity(
    tableName = "activity_events",
    indices = [Index(value = ["linkId"]), Index(value = ["timestamp"])]
)
data class ActivityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val linkId: Long?,
    val linkTitle: String?,
    val eventType: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun type(): ActivityEventType = runCatching { ActivityEventType.valueOf(eventType) }.getOrDefault(ActivityEventType.CREATED)
}

@Dao
interface SharedLinkDao {
    @Query("SELECT * FROM shared_links ORDER BY isPinned DESC, createdAt DESC")
    fun observeAllLinks(): Flow<List<SharedLinkEntity>>

    @Query("SELECT * FROM shared_links WHERE id = :id LIMIT 1")
    fun observeLinkById(id: Long): Flow<SharedLinkEntity?>

    @Query("SELECT * FROM shared_links WHERE id = :id LIMIT 1")
    suspend fun getLinkById(id: Long): SharedLinkEntity?

    @Query("SELECT * FROM shared_links WHERE token = :token LIMIT 1")
    suspend fun getLinkByToken(token: String): SharedLinkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(link: SharedLinkEntity): Long

    @Update
    suspend fun update(link: SharedLinkEntity)

    @Query("UPDATE shared_links SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE shared_links SET isPaused = :paused WHERE id = :id")
    suspend fun setPaused(id: Long, paused: Boolean)

    @Query("UPDATE shared_links SET expiresAt = :expiresAt WHERE id = :id")
    suspend fun setExpiresAt(id: Long, expiresAt: Long?)

    @Query("UPDATE shared_links SET displayTitle = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query(
        "UPDATE shared_links SET downloadCount = downloadCount + 1, " +
            "bytesServed = bytesServed + :bytes, lastDownloadedAt = :now WHERE id = :id"
    )
    suspend fun recordDownload(id: Long, bytes: Long, now: Long)

    @Query("DELETE FROM shared_links WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM shared_links")
    suspend fun getAllLinksOnce(): List<SharedLinkEntity>
}

@Dao
interface ActivityEventDao {
    @Query("SELECT * FROM activity_events ORDER BY timestamp DESC LIMIT 400")
    fun observeAllEvents(): Flow<List<ActivityEventEntity>>

    @Query("SELECT * FROM activity_events WHERE linkId = :linkId ORDER BY timestamp DESC LIMIT 100")
    fun observeEventsForLink(linkId: Long): Flow<List<ActivityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ActivityEventEntity): Long

    @Query("DELETE FROM activity_events")
    suspend fun clearAll()
}

@Database(
    entities = [SharedLinkEntity::class, ActivityEventEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sharedLinkDao(): SharedLinkDao
    abstract fun activityEventDao(): ActivityEventDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shared_links ADD COLUMN publicUrl TEXT")
                db.execSQL("ALTER TABLE shared_links ADD COLUMN hostProvider TEXT")
                db.execSQL("ALTER TABLE shared_links ADD COLUMN isCloudLink INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tamim_downloader.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
