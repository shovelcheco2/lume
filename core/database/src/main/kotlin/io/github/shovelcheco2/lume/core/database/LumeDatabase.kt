package io.github.shovelcheco2.lume.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.shovelcheco2.lume.core.database.dao.AlbumDao
import io.github.shovelcheco2.lume.core.database.dao.CollectionPrefsDao
import io.github.shovelcheco2.lume.core.database.dao.DuplicatesDao
import io.github.shovelcheco2.lume.core.database.dao.EditDao
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.dao.MemoryDao
import io.github.shovelcheco2.lume.core.database.dao.PeopleDao
import io.github.shovelcheco2.lume.core.database.dao.SearchDao
import io.github.shovelcheco2.lume.core.database.dao.SyncStateDao
import io.github.shovelcheco2.lume.core.database.dao.TripDao
import io.github.shovelcheco2.lume.core.database.dao.VaultDao
import io.github.shovelcheco2.lume.core.database.model.AlbumEntity
import io.github.shovelcheco2.lume.core.database.model.AlbumItemEntity
import io.github.shovelcheco2.lume.core.database.model.CollectionSectionEntity
import io.github.shovelcheco2.lume.core.database.model.EditRecipeEntity
import io.github.shovelcheco2.lume.core.database.model.FaceEntity
import io.github.shovelcheco2.lume.core.database.model.FaceScanEntity
import io.github.shovelcheco2.lume.core.database.model.LiveTextEntity
import io.github.shovelcheco2.lume.core.database.model.MediaEntity
import io.github.shovelcheco2.lume.core.database.model.MediaHashEntity
import io.github.shovelcheco2.lume.core.database.model.PersonEntity
import io.github.shovelcheco2.lume.core.database.model.MediaFeatureEntity
import io.github.shovelcheco2.lume.core.database.model.MemoryEntity
import io.github.shovelcheco2.lume.core.database.model.MemoryItemEntity
import io.github.shovelcheco2.lume.core.database.model.PinnedCollectionEntity
import io.github.shovelcheco2.lume.core.database.model.GeoCacheEntity
import io.github.shovelcheco2.lume.core.database.model.SearchFtsEntity
import io.github.shovelcheco2.lume.core.database.model.SearchMlEntity
import io.github.shovelcheco2.lume.core.database.model.SearchRecentEntity
import io.github.shovelcheco2.lume.core.database.model.SyncStateEntity
import io.github.shovelcheco2.lume.core.database.model.TripExclusionEntity
import io.github.shovelcheco2.lume.core.database.model.VaultItemEntity

/**
 * Every schema change needs a hand-written migration in [LumeMigrations] and a test in `MigrationTest`;
 * the database holds user data (hidden flags, albums, captions), so destructive fallback is never allowed.
 */
@Database(
    entities = [
        MediaEntity::class,
        SyncStateEntity::class,
        AlbumEntity::class,
        AlbumItemEntity::class,
        PinnedCollectionEntity::class,
        CollectionSectionEntity::class,
        VaultItemEntity::class,
        MemoryEntity::class,
        MemoryItemEntity::class,
        MediaFeatureEntity::class,
        SearchFtsEntity::class,
        SearchMlEntity::class,
        GeoCacheEntity::class,
        SearchRecentEntity::class,
        PersonEntity::class,
        FaceEntity::class,
        FaceScanEntity::class,
        MediaHashEntity::class,
        EditRecipeEntity::class,
        TripExclusionEntity::class,
        LiveTextEntity::class,
    ],
    version = 11,
    exportSchema = true,
)
abstract class LumeDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun albumDao(): AlbumDao
    abstract fun collectionPrefsDao(): CollectionPrefsDao
    abstract fun vaultDao(): VaultDao
    abstract fun memoryDao(): MemoryDao
    abstract fun searchDao(): SearchDao
    abstract fun peopleDao(): PeopleDao
    abstract fun duplicatesDao(): DuplicatesDao
    abstract fun editDao(): EditDao
    abstract fun tripDao(): TripDao

    companion object {
        const val NAME = "lume.db"

        val DEFAULT_PINNED_KEYS = listOf("smart:FAVORITES", "smart:SCREENSHOTS")
    }
}
