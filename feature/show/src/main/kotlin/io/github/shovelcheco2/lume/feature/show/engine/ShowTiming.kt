package io.github.shovelcheco2.lume.feature.show.engine

data class VideoWindow(val startMs: Long, val endMs: Long?)

object ShowTiming {
    fun mosaicFactor(tiles: Int): Float = 1f + 0.35f * (tiles - 1).coerceAtLeast(0)

    fun photoHoldMs(scene: Scene, settings: ShowSettings, isTitle: Boolean = false): Long? {
        val movie = settings.movie
        if (isTitle && movie != null && scene is Scene.Single && !scene.isVideo) return movie.titleCardMs
        val seconds = settings.photoSeconds.coerceIn(ShowSettings.MIN_PHOTO_SECONDS, ShowSettings.MAX_PHOTO_SECONDS)
        return when (scene) {
            is Scene.Single -> if (scene.isVideo) null else (seconds * 1000).toLong()
            is Scene.Mosaic -> (seconds * mosaicFactor(scene.items.size) * 1000).toLong()
        }
    }

    fun transition(settings: ShowSettings): ShowTransition =
        if (settings.transition != ShowTransition.Theme) {
            settings.transition
        } else {
            when (settings.theme) {
                ShowTheme.Push -> ShowTransition.Push
                ShowTheme.Reflections -> ShowTransition.Zoom
                else -> ShowTransition.Dissolve
            }
        }

    fun transitionMs(settings: ShowSettings): Long = when (transition(settings)) {
        ShowTransition.None -> 0L
        ShowTransition.Push -> 700L
        else -> when (settings.theme) {
            ShowTheme.Classic -> 600L
            ShowTheme.Magazine -> 800L
            else -> 1000L
        }
    }

    fun videoWindow(settings: ShowSettings, durationMs: Long): VideoWindow {
        val limit = settings.videoLimitSeconds.coerceAtLeast(1) * 1000L
        return when (settings.videoMode) {
            VideoMode.Full -> VideoWindow(0L, null)
            VideoMode.LimitSeconds -> VideoWindow(0L, limit)
            VideoMode.Clip -> {
                if (durationMs <= 0L || durationMs <= limit) {
                    VideoWindow(0L, if (durationMs <= 0L) limit else null)
                } else {
                    // Openings are often shaky framing; start a third in, but never past the point the clip fits.
                    val start = (durationMs / 3).coerceAtMost(durationMs - limit)
                    VideoWindow(start, start + limit)
                }
            }
        }
    }
}
