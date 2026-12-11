package io.github.shovelcheco2.lume.core.player

import android.net.Uri
import io.github.shovelcheco2.lume.core.media.model.MediaItem

enum class ClipKind { Full, MotionPhoto, LivePhoto }

sealed interface ClipSource {
    val kind: ClipKind
    val uri: Uri

    data class WholeFile(override val kind: ClipKind, override val uri: Uri) : ClipSource

    data class Trailer(override val uri: Uri, val offsetFromEnd: Long) : ClipSource {
        override val kind: ClipKind get() = ClipKind.MotionPhoto
    }
}

fun MediaItem.defaultClipKind(): ClipKind? = when {
    isVideo -> ClipKind.Full
    motionPhoto != null -> ClipKind.MotionPhoto
    livePhotoVideo != null -> ClipKind.LivePhoto
    else -> null
}

/**
 * Resolves [requested] against what the item really has. A request that does not apply
 * (e.g. [ClipKind.Full] on a Motion Photo, or a Live clip on a plain video) falls back to
 * [defaultClipKind] so the viewer never ends up with an empty player for playable items.
 */
fun MediaItem.clipSource(requested: ClipKind = ClipKind.Full): ClipSource? {
    val motion = motionPhoto
    val live = livePhotoVideo
    return when {
        requested == ClipKind.Full && isVideo -> ClipSource.WholeFile(ClipKind.Full, uri)
        requested == ClipKind.MotionPhoto && motion != null && !isVideo -> ClipSource.Trailer(uri, motion.videoOffsetFromEnd)
        requested == ClipKind.LivePhoto && live != null -> ClipSource.WholeFile(ClipKind.LivePhoto, live)
        else -> {
            val fallback = defaultClipKind() ?: return null
            if (fallback == requested) null else clipSource(fallback)
        }
    }
}

/**
 * Position inside the motion clip that matches the still photo, or null when unknown.
 * Used to settle on the key frame after a Motion Photo plays.
 */
fun MediaItem.motionStillPositionMs(): Long? =
    motionPhoto?.presentationTimestampUs?.takeIf { it >= 0 }?.let { it / 1000 }
