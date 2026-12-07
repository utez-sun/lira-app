package com.lira.tracker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lira.tracker.data.model.ArtistEntity
import com.lira.tracker.data.model.ListenerRecord

@Database(
    entities = [ListenerRecord::class, ArtistEntity::class],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun listenerDao(): ListenerDao
    abstract fun artistDao(): ArtistDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `artists` (`artistId` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`artistId`))"
                )
                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT OR IGNORE INTO `artists` (`artistId`, `name`, `createdAt`) VALUES ('24578741', 'LIRA ULTRA', $now)"
                )
                db.execSQL(
                    "ALTER TABLE `listener_records` ADD COLUMN `artistId` TEXT NOT NULL DEFAULT '24578741'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `likes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `lastReleaseTitle` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `lastReleaseId` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `topTracksJson` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `avatarUrl` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `alsoAlbumsCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `chartPosition` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `genresText` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `concertInfo` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `linksJson` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `artists` ADD COLUMN `lastReleaseCoverUrl` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lira_tracker.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
