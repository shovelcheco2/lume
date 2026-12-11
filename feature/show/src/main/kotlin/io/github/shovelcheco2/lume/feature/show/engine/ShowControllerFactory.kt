package io.github.shovelcheco2.lume.feature.show.engine

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import io.github.shovelcheco2.lume.feature.show.audio.ShowAudio
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject

class ShowControllerFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pool: LumePlayerPool,
) {
    fun create(
        items: List<MediaItem>,
        settings: ShowSettings,
        scope: CoroutineScope,
        screenAspect: Float = ShowPlanner.DEFAULT_SCREEN_ASPECT,
    ): ShowController = ShowController(
        items = items,
        settings = settings,
        scope = scope,
        videos = PooledSceneVideoFactory(pool),
        music = ShowAudio(context),
        screenAspect = screenAspect,
    )
}
