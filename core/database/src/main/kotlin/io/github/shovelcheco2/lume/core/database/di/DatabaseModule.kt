package io.github.shovelcheco2.lume.core.database.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.shovelcheco2.lume.core.database.LumeDatabase
import io.github.shovelcheco2.lume.core.database.LumeMigrations
import io.github.shovelcheco2.lume.core.database.dao.AlbumDao
import io.github.shovelcheco2.lume.core.database.dao.CollectionPrefsDao
import io.github.shovelcheco2.lume.core.database.dao.DuplicatesDao
import io.github.shovelcheco2.lume.core.database.dao.EditDao
import io.github.shovelcheco2.lume.core.database.dao.TripDao
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.dao.MemoryDao
import io.github.shovelcheco2.lume.core.database.dao.PeopleDao
import io.github.shovelcheco2.lume.core.database.dao.SearchDao
import io.github.shovelcheco2.lume.core.database.dao.SyncStateDao
import io.github.shovelcheco2.lume.core.database.dao.VaultDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): LumeDatabase =
        Room.databaseBuilder(context, LumeDatabase::class.java, LumeDatabase.NAME)
            .addMigrations(*LumeMigrations.ALL)
            .addCallback(LumeMigrations.CALLBACK)
            .build()

    @Provides
    fun mediaDao(db: LumeDatabase): MediaDao = db.mediaDao()

    @Provides
    fun albumDao(db: LumeDatabase): AlbumDao = db.albumDao()

    @Provides
    fun collectionPrefsDao(db: LumeDatabase): CollectionPrefsDao = db.collectionPrefsDao()

    @Provides
    fun vaultDao(db: LumeDatabase): VaultDao = db.vaultDao()

    @Provides
    fun memoryDao(db: LumeDatabase): MemoryDao = db.memoryDao()

    @Provides
    fun searchDao(db: LumeDatabase): SearchDao = db.searchDao()

    @Provides
    fun peopleDao(db: LumeDatabase): PeopleDao = db.peopleDao()

    @Provides
    fun duplicatesDao(db: LumeDatabase): DuplicatesDao = db.duplicatesDao()

    @Provides
    fun editDao(db: LumeDatabase): EditDao = db.editDao()

    @Provides
    fun tripDao(db: LumeDatabase): TripDao = db.tripDao()

    @Provides
    fun syncStateDao(db: LumeDatabase): SyncStateDao = db.syncStateDao()
}
