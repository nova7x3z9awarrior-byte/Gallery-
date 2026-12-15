package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaKey: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_albums")
data class CustomAlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "custom_album_entries",
    primaryKeys = ["albumId", "mediaKey"]
)
data class CustomAlbumEntryEntity(
    val albumId: Long,
    val mediaKey: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String,
    val originalDisplayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val hiddenAt: Long = System.currentTimeMillis(),
    val isEncrypted: Boolean = true
)

@Dao
interface GalleryDao {
    @Query("SELECT mediaKey FROM favorites")
    fun observeFavoriteKeys(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaKey = :mediaKey")
    suspend fun removeFavorite(mediaKey: String)

    @Query("DELETE FROM favorites WHERE mediaKey IN (:mediaKeys)")
    suspend fun removeFavorites(mediaKeys: List<String>)

    @Query("SELECT * FROM custom_albums ORDER BY createdAt DESC")
    fun observeCustomAlbums(): Flow<List<CustomAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomAlbum(album: CustomAlbumEntity): Long

    @Query("UPDATE custom_albums SET name = :newName WHERE id = :albumId")
    suspend fun renameCustomAlbum(albumId: Long, newName: String)

    @Query("DELETE FROM custom_albums WHERE id = :albumId")
    suspend fun deleteCustomAlbum(albumId: Long)

    @Query("SELECT * FROM custom_album_entries")
    fun observeCustomAlbumEntries(): Flow<List<CustomAlbumEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbumEntry(entry: CustomAlbumEntryEntity)

    @Query("DELETE FROM custom_album_entries WHERE albumId = :albumId AND mediaKey IN (:mediaKeys)")
    suspend fun removeEntriesFromAlbum(albumId: Long, mediaKeys: List<String>)

    @Query("DELETE FROM custom_album_entries WHERE albumId = :albumId")
    suspend fun deleteEntriesForAlbum(albumId: Long)

    @Query("SELECT * FROM vault_items ORDER BY hiddenAt DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultItemEntity): Long

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteVaultItem(id: Long)

    @Query("DELETE FROM vault_items WHERE id IN (:ids)")
    suspend fun deleteVaultItems(ids: List<Long>)
}

@Database(
    entities = [
        FavoriteEntity::class,
        CustomAlbumEntity::class,
        CustomAlbumEntryEntity::class,
        VaultItemEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun galleryDao(): GalleryDao

    companion object {
        @Volatile
        private var INSTANCE: GalleryDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favorites_new` (`mediaKey` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaKey`))"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `favorites_new` (`mediaKey`, `addedAt`) SELECT 'IMAGE_' || `mediaId`, `addedAt` FROM `favorites`"
                )
                db.execSQL("DROP TABLE `favorites`")
                db.execSQL("ALTER TABLE `favorites_new` RENAME TO `favorites`")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_album_entries_new` (`albumId` INTEGER NOT NULL, `mediaKey` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`albumId`, `mediaKey`))"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `custom_album_entries_new` (`albumId`, `mediaKey`, `addedAt`) SELECT `albumId`, 'IMAGE_' || `mediaId`, `addedAt` FROM `custom_album_entries`"
                )
                db.execSQL("DROP TABLE `custom_album_entries`")
                db.execSQL("ALTER TABLE `custom_album_entries_new` RENAME TO `custom_album_entries`")

                db.execSQL("ALTER TABLE `vault_items` ADD COLUMN `isEncrypted` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): GalleryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GalleryDatabase::class.java,
                    "lumina_gallery.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
