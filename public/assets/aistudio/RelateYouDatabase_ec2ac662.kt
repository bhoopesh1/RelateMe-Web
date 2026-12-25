package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CachedSpaceEntity::class,
        CachedTreeEntity::class,
        CachedPersonEntity::class,
        CachedPrivateContactEntity::class,
        CachedRelationshipEntity::class,
        CachedCustomTemplateEntity::class,
        CachedCallingNameEntity::class,
        CachedEventEntity::class,
        CachedMemoryEntity::class,
        CachedLendingRecordEntity::class,
        PendingMutationEntity::class,
        SyncConflictEntity::class,
    ],
    version = 5,
    exportSchema = false
)
abstract class RelateYouDatabase : RoomDatabase() {
    abstract fun dao(): RelateYouDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_persons ADD COLUMN state TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_persons ADD COLUMN district TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_lending_records` (
                        `id` TEXT NOT NULL,
                        `spaceId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `memberUidsJoined` TEXT NOT NULL,
                        `personId` TEXT NOT NULL,
                        `personNameSnapshot` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `itemName` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `givenOrTakenDate` TEXT NOT NULL,
                        `returnDate` TEXT NOT NULL,
                        `returned` INTEGER NOT NULL,
                        `version` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_memories ADD COLUMN createdAtMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_trees ADD COLUMN parentTreeId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_trees ADD COLUMN anchorPersonId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_persons ADD COLUMN age TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_persons ADD COLUMN place TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: RelateYouDatabase? = null

        fun getInstance(context: Context): RelateYouDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RelateYouDatabase::class.java,
                    "relate_you_cache.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
