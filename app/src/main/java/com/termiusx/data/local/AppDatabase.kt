package com.termiusx.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HostGroupEntity::class,
        HostEntity::class,
        KeychainEntity::class,
        SnippetEntity::class,
        PortForwardEntity::class,
        KnownHostEntity::class,
        SessionLogEntity::class,
        CommandHistoryEntity::class,
        RecentConnectionEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun hostGroupDao(): HostGroupDao
    abstract fun hostDao(): HostDao
    abstract fun keychainDao(): KeychainDao
    abstract fun snippetDao(): SnippetDao
    abstract fun portForwardDao(): PortForwardDao
    abstract fun knownHostDao(): KnownHostDao
    abstract fun sessionLogDao(): SessionLogDao
    abstract fun commandHistoryDao(): CommandHistoryDao
    abstract fun recentConnectionDao(): RecentConnectionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema v1 -> v2 compatibility no-op guard for existing installs
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE hosts ADD COLUMN customColorHex TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE hosts ADD COLUMN compressionEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE hosts ADD COLUMN legacyAlgorithms INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE hosts ADD COLUMN connectTimeoutSec INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE hosts ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE keychain_entries ADD COLUMN keystoreAlias TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE port_forwards ADD COLUMN autoStart INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS command_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        command TEXT NOT NULL,
                        hostId INTEGER,
                        usedAt INTEGER NOT NULL,
                        useCount INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recent_connections (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        label TEXT NOT NULL,
                        targetSpec TEXT NOT NULL,
                        protocol TEXT NOT NULL,
                        hostId INTEGER,
                        connectedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "termivault.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
