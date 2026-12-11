package io.github.shovelcheco2.lume

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import io.github.shovelcheco2.lume.core.media.di.MediaScope
import io.github.shovelcheco2.lume.core.media.memories.work.MemoryScheduler
import io.github.shovelcheco2.lume.core.media.search.work.SearchScheduler
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import io.github.shovelcheco2.lume.core.media.vault.Vault
import io.github.shovelcheco2.lume.launch.AppShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class LumeApplication : Application(), SingletonImageLoader.Factory {
    @Inject lateinit var imageLoader: Provider<ImageLoader>
    @Inject lateinit var mediaSync: MediaSync
    @Inject lateinit var vault: Vault
    @Inject lateinit var memories: MemoryScheduler
    @Inject lateinit var search: SearchScheduler
    @Inject @field:MediaScope lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        mediaSync.start()
        // Settles any hide or restore the process did not live to finish.
        scope.launch { runCatching { vault.repair() } }
        memories.ensureScheduled()
        search.ensureScheduled()
        AppShortcuts.publish(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}
