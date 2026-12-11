package io.github.shovelcheco2.lume.core.media.di

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.shovelcheco2.lume.core.media.actions.MediaActions
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.collections.RoomCollectionsRepository
import io.github.shovelcheco2.lume.core.media.geo.AssetReverseGeocoder
import io.github.shovelcheco2.lume.core.media.geo.ReverseGeocoder
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.memories.MemoryWork
import io.github.shovelcheco2.lume.core.media.memories.RoomMemoriesRepository
import io.github.shovelcheco2.lume.core.media.memories.work.MemoryScheduler
import io.github.shovelcheco2.lume.core.media.actions.MediaStoreActions
import io.github.shovelcheco2.lume.core.media.permission.AndroidMediaPermissions
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissions
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.repository.RoomMediaRepository
import io.github.shovelcheco2.lume.core.media.search.RoomSearchRepository
import io.github.shovelcheco2.lume.core.media.search.SearchRepository
import io.github.shovelcheco2.lume.core.media.duplicates.DuplicatesRepository
import io.github.shovelcheco2.lume.core.media.duplicates.RoomDuplicatesRepository
import io.github.shovelcheco2.lume.core.media.edit.EditRepository
import io.github.shovelcheco2.lume.core.media.edit.EditSaver
import io.github.shovelcheco2.lume.core.media.edit.MediaStoreEditSaver
import io.github.shovelcheco2.lume.core.media.edit.RoomEditRepository
import io.github.shovelcheco2.lume.core.media.people.FaceAnalyzer
import io.github.shovelcheco2.lume.core.media.people.PeopleRepository
import io.github.shovelcheco2.lume.core.media.people.PlayServicesFaceAnalyzer
import io.github.shovelcheco2.lume.core.media.people.RoomPeopleRepository
import io.github.shovelcheco2.lume.core.media.search.ml.ImageRecognizers
import io.github.shovelcheco2.lume.core.media.search.ml.MlKitRecognizers
import io.github.shovelcheco2.lume.core.media.sync.AndroidMediaStoreSource
import io.github.shovelcheco2.lume.core.media.sync.MediaStoreSource
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import io.github.shovelcheco2.lume.core.media.sync.MediaSyncManager
import io.github.shovelcheco2.lume.core.media.thumbnail.MediaThumbnailFetcher
import io.github.shovelcheco2.lume.core.media.thumbnail.FaceCropFetcher
import io.github.shovelcheco2.lume.core.media.thumbnail.FaceCropKeyer
import io.github.shovelcheco2.lume.core.media.thumbnail.MediaThumbnailKeyer
import io.github.shovelcheco2.lume.core.media.vault.FileVaultStore
import io.github.shovelcheco2.lume.core.media.vault.MediaStorePublicMedia
import io.github.shovelcheco2.lume.core.media.vault.PublicMedia
import io.github.shovelcheco2.lume.core.media.vault.VaultFiles
import io.github.shovelcheco2.lume.core.media.vault.VaultStore
import io.github.shovelcheco2.lume.core.media.vault.VaultThumbnails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toOkioPath
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MediaScope

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaBindings {
    @Binds abstract fun repository(impl: RoomMediaRepository): MediaRepository
    @Binds abstract fun collections(impl: RoomCollectionsRepository): CollectionsRepository
    @Binds abstract fun geocoder(impl: AssetReverseGeocoder): ReverseGeocoder
    @Binds abstract fun actions(impl: MediaStoreActions): MediaActions
    @Binds abstract fun permissions(impl: AndroidMediaPermissions): MediaPermissions
    @Binds abstract fun sync(impl: MediaSyncManager): MediaSync
    @Binds abstract fun source(impl: AndroidMediaStoreSource): MediaStoreSource
    @Binds abstract fun publicMedia(impl: MediaStorePublicMedia): PublicMedia
    @Binds abstract fun memories(impl: RoomMemoriesRepository): MemoriesRepository
    @Binds abstract fun memoryWork(impl: MemoryScheduler): MemoryWork
    @Binds abstract fun search(impl: RoomSearchRepository): SearchRepository
    @Binds abstract fun recognizers(impl: MlKitRecognizers): ImageRecognizers
    @Binds abstract fun faces(impl: PlayServicesFaceAnalyzer): FaceAnalyzer
    @Binds abstract fun people(impl: RoomPeopleRepository): PeopleRepository
    @Binds abstract fun duplicates(impl: RoomDuplicatesRepository): DuplicatesRepository
    @Binds abstract fun edits(impl: RoomEditRepository): EditRepository
    @Binds abstract fun editSaver(impl: MediaStoreEditSaver): EditSaver
}

@Module
@InstallIn(SingletonComponent::class)
object MediaModule {
    @Provides
    @Singleton
    @MediaScope
    fun scope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun vaultStore(@ApplicationContext context: Context): VaultStore =
        FileVaultStore(VaultFiles.dir(context), VaultFiles.thumbDir(context), VaultFiles.authority(context))

    @Provides
    @Singleton
    fun imageLoader(@ApplicationContext context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(MediaThumbnailKeyer())
                add(FaceCropKeyer())
                add(FaceCropFetcher.Factory(context.contentResolver))
                add(
                    MediaThumbnailFetcher.Factory(
                        context.contentResolver,
                        VaultThumbnails(VaultFiles.dir(context), VaultFiles.thumbDir(context)),
                    ),
                )
                add(VideoFrameDecoder.Factory())
                // Only full-size loads reach it: grid thumbnails come from MediaThumbnailFetcher as still bitmaps.
                add(AnimatedImageDecoder.Factory())
            }
            .memoryCache {
                // Grid thumbnails are small and re-shown constantly; a large share of the heap pays off.
                MemoryCache.Builder().maxSizePercent(context, 0.30).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("images").toOkioPath())
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .build()
}
