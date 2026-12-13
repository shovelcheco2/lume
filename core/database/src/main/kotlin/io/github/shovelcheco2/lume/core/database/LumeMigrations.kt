package io.github.shovelcheco2.lume.core.database

import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object LumeMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            listOf(
                "isScreenshot INTEGER NOT NULL DEFAULT 0",
                "isScreenRecording INTEGER NOT NULL DEFAULT 0",
                "caption TEXT DEFAULT NULL",
                "latitude REAL DEFAULT NULL",
                "longitude REAL DEFAULT NULL",
                "metaScannedStamp INTEGER NOT NULL DEFAULT -1",
                "isSelfie INTEGER NOT NULL DEFAULT 0",
                "isAnimated INTEGER NOT NULL DEFAULT 0",
                "isEdited INTEGER NOT NULL DEFAULT 0",
                "placeCity TEXT DEFAULT NULL",
                "placeRegion TEXT DEFAULT NULL",
                "placeCountry TEXT DEFAULT NULL",
            ).forEach { db.execSQL("ALTER TABLE media ADD COLUMN $it") }
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_isScreenshot_dateTaken` ON `media` (`isScreenshot`, `dateTaken`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `album` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                    "`coverMediaId` INTEGER, `parentFolderId` INTEGER, `isFolder` INTEGER NOT NULL DEFAULT 0, " +
                    "FOREIGN KEY(`parentFolderId`) REFERENCES `album`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_album_parentFolderId_sortOrder` ON `album` (`parentFolderId`, `sortOrder`)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `album_item` (`albumId` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, " +
                    "`addedAt` INTEGER NOT NULL, `position` INTEGER NOT NULL, PRIMARY KEY(`albumId`, `mediaId`), " +
                    "FOREIGN KEY(`albumId`) REFERENCES `album`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_album_item_mediaId` ON `album_item` (`mediaId`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_album_item_albumId_position` ON `album_item` (`albumId`, `position`)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `pinned_collection` (`key` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`key`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `collection_section` (`section` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                    "`collapsed` INTEGER NOT NULL DEFAULT 0, `visible` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`section`))",
            )
            seedPinned(db)
            // The new flags are derived during sync, but incremental syncs only revisit changed rows; dropping the
            // sync state makes the next sync a full pass that fills them for the whole library. App columns
            // (hidden, motion, pairs) are kept because the upsert never touches them.
            db.execSQL("DELETE FROM sync_state")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `vault_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`state` INTEGER NOT NULL, `batchId` INTEGER NOT NULL, `fileName` TEXT NOT NULL, `sha256` TEXT, " +
                    "`sizeBytes` INTEGER NOT NULL, `originalId` INTEGER NOT NULL, `originalUri` TEXT NOT NULL, " +
                    "`volume` TEXT NOT NULL, `relativePath` TEXT, `displayName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, " +
                    "`mediaType` INTEGER NOT NULL, `dateTaken` INTEGER NOT NULL, `dateModified` INTEGER NOT NULL, " +
                    "`orientation` INTEGER NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, " +
                    "`durationMs` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, `partnerId` INTEGER, " +
                    "`restoreUri` TEXT, `createdAt` INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_item_batchId` ON `vault_item` (`batchId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_item_state` ON `vault_item` (`state`)")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `memory` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`key` TEXT NOT NULL, `kind` TEXT NOT NULL, `subject` TEXT, `title` TEXT NOT NULL, `subtitle` TEXT, " +
                    "`fromDay` INTEGER NOT NULL, `toDay` INTEGER NOT NULL, `startDate` INTEGER NOT NULL, " +
                    "`endDate` INTEGER NOT NULL, `coverId` INTEGER, `keyIds` TEXT NOT NULL, `music` TEXT, " +
                    "`look` TEXT NOT NULL, `duration` TEXT NOT NULL, `fullVideos` INTEGER, " +
                    "`editedFlags` INTEGER NOT NULL DEFAULT 0, `isFavorite` INTEGER NOT NULL DEFAULT 0, " +
                    "`feedback` INTEGER NOT NULL DEFAULT 0, `score` REAL NOT NULL, `createdAt` INTEGER NOT NULL, " +
                    "`generatedAt` INTEGER NOT NULL, `lastShownAt` INTEGER, `musicTitle` TEXT DEFAULT NULL)",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_memory_key` ON `memory` (`key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_memory_feedback_score` ON `memory` (`feedback`, `score`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `memory_item` (`memoryId` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, " +
                    "`position` INTEGER NOT NULL, PRIMARY KEY(`memoryId`, `mediaId`), " +
                    "FOREIGN KEY(`memoryId`) REFERENCES `memory`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_memory_item_mediaId` ON `memory_item` (`mediaId`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_memory_item_memoryId_position` ON `memory_item` (`memoryId`, `position`)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `media_feature` (`mediaId` INTEGER NOT NULL, `stamp` INTEGER NOT NULL, " +
                    "`dHash` INTEGER NOT NULL, `colorSpread` REAL NOT NULL, PRIMARY KEY(`mediaId`))",
            )
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS `search_fts` USING FTS4(`name` TEXT NOT NULL, `place` TEXT NOT NULL, " +
                    "`album` TEXT NOT NULL, `ocr` TEXT NOT NULL, `labels` TEXT NOT NULL, `caption` TEXT NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `search_ml` (`mediaId` INTEGER NOT NULL, `stamp` INTEGER NOT NULL, " +
                    "`version` INTEGER NOT NULL, `ocr` TEXT NOT NULL, `labels` TEXT NOT NULL, PRIMARY KEY(`mediaId`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `geo_cache` (`cell` TEXT NOT NULL, `subLocality` TEXT, `locality` TEXT, " +
                    "`adminArea` TEXT, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`cell`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `search_recent` (`key` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                    "`usedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))",
            )
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `person` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT, " +
                    "`keyFaceId` INTEGER, `keyChosen` INTEGER NOT NULL DEFAULT 0, `isFavorite` INTEGER NOT NULL DEFAULT 0, " +
                    "`hidden` INTEGER NOT NULL DEFAULT 0, `kind` INTEGER NOT NULL DEFAULT 0, " +
                    "`userEdited` INTEGER NOT NULL DEFAULT 0, `centroid` BLOB, `createdAt` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `face` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`mediaId` INTEGER NOT NULL, `boxLeft` REAL NOT NULL, `boxTop` REAL NOT NULL, `boxRight` REAL NOT NULL, " +
                    "`boxBottom` REAL NOT NULL, `quality` REAL NOT NULL, `embedding` BLOB NOT NULL, `personId` INTEGER, " +
                    "`locked` INTEGER NOT NULL DEFAULT 0, `rejectedPersonId` INTEGER, FOREIGN KEY(`personId`) " +
                    "REFERENCES `person`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_face_mediaId` ON `face` (`mediaId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_face_personId` ON `face` (`personId`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `face_scan` (`mediaId` INTEGER NOT NULL, `stamp` INTEGER NOT NULL, " +
                    "`version` INTEGER NOT NULL, `faces` INTEGER NOT NULL, PRIMARY KEY(`mediaId`))",
            )
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `media_hash` (`mediaId` INTEGER NOT NULL, `stamp` INTEGER NOT NULL, " +
                    "`h0` INTEGER NOT NULL, `h1` INTEGER NOT NULL, `h2` INTEGER NOT NULL, `h3` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`mediaId`))",
            )
        }
    }

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `person` ADD COLUMN `isMe` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `edit_recipe` (`mediaId` INTEGER NOT NULL, `recipe` TEXT NOT NULL, " +
                    "`sourceStamp` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaId`))",
            )
        }
    }

    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `trip_exclusion` (`mediaId` INTEGER NOT NULL, PRIMARY KEY(`mediaId`))")
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `live_text` (`mediaId` INTEGER NOT NULL, `stamp` INTEGER NOT NULL, " +
                    "`version` INTEGER NOT NULL, `data` BLOB NOT NULL, PRIMARY KEY(`mediaId`))",
            )
        }
    }

    val ALL = arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
        MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
    )

    val CALLBACK = object : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) = seedPinned(db)
    }

    private fun seedPinned(db: SupportSQLiteDatabase) {
        LumeDatabase.DEFAULT_PINNED_KEYS.forEachIndexed { i, key ->
            db.execSQL("INSERT OR IGNORE INTO pinned_collection (`key`, position) VALUES (?, ?)", arrayOf<Any>(key, i))
        }
    }
}
