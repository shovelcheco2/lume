package io.github.shovelcheco2.lume.launch

import io.github.shovelcheco2.lume.feature.collections.PickerKind
import io.github.shovelcheco2.lume.feature.collections.PickerRequest

enum class AppShortcut(val id: String) {
    SEARCH("search"),
    FAVORITES("favorites"),
    RECENTS("recents"),
    MEMORIES("memories"),
    ;

    companion object {
        fun fromId(id: String?): AppShortcut? = entries.firstOrNull { it.id == id }
    }
}

sealed interface LaunchTarget {
    data class Shortcut(val shortcut: AppShortcut) : LaunchTarget

    data class Media(val id: Long) : LaunchTarget

    data class Memory(val id: Long) : LaunchTarget

    /** Another app asked to show [uri]. [mediaStoreId] is set for MediaStore items, which may be in the library. */
    data class External(val uri: String, val mimeType: String?, val mediaStoreId: Long?) : LaunchTarget
}

object LaunchLinks {
    const val SCHEME = "lume"
    const val SHORTCUT_HOST = "shortcut"
    const val WIDGET_HOST = "widget"

    fun shortcut(shortcut: AppShortcut) = "$SCHEME://$SHORTCUT_HOST/${shortcut.id}"
    fun media(id: Long) = "$SCHEME://$WIDGET_HOST/media/$id"
    fun memory(id: Long) = "$SCHEME://$WIDGET_HOST/memory/$id"

    fun parse(
        action: String?,
        uri: String?,
        scheme: String?,
        host: String?,
        pathSegments: List<String>,
        mimeType: String?,
    ): LaunchTarget? {
        if (action != ACTION_VIEW || uri == null) return null
        if (scheme == SCHEME) {
            return when (host) {
                SHORTCUT_HOST -> AppShortcut.fromId(pathSegments.firstOrNull())?.let(LaunchTarget::Shortcut)
                WIDGET_HOST -> {
                    val id = pathSegments.getOrNull(1)?.toLongOrNull() ?: return null
                    when (pathSegments.firstOrNull()) {
                        "media" -> LaunchTarget.Media(id)
                        "memory" -> LaunchTarget.Memory(id)
                        else -> null
                    }
                }
                else -> null
            }
        }
        if (scheme != "content" && scheme != "file") return null
        if (mimeType != null && !mimeType.startsWith("image/") && !mimeType.startsWith("video/")) return null
        return LaunchTarget.External(uri, mimeType, mediaStoreId(scheme, host, pathSegments))
    }

    /** Id of `content://media/<volume>/(images|video|file)/media/<id>`-style links, the ones MediaStore hands out. */
    fun mediaStoreId(scheme: String?, host: String?, pathSegments: List<String>): Long? {
        if (scheme != "content" || host != "media") return null
        if (pathSegments.size < 3 || "picker" in pathSegments) return null
        return pathSegments.last().toLongOrNull()
    }

    private const val ACTION_VIEW = "android.intent.action.VIEW"
}

object PickerIntents {
    private const val ACTION_GET_CONTENT = "android.intent.action.GET_CONTENT"
    private const val ACTION_PICK = "android.intent.action.PICK"

    /**
     * What a GET_CONTENT or PICK intent asks for, or null when it wants nothing a gallery holds. [extraMimeTypes]
     * (EXTRA_MIME_TYPES) narrows a wildcard [type]; PICK names the kind through its MediaStore [dataPath] instead.
     */
    fun request(
        action: String?,
        type: String?,
        extraMimeTypes: List<String>?,
        allowMultiple: Boolean,
        dataPath: String? = null,
    ): PickerRequest? {
        if (action != ACTION_GET_CONTENT && action != ACTION_PICK) return null
        val types = extraMimeTypes?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
            ?: listOfNotNull(type ?: pathType(dataPath))
        val kinds = if (types.isEmpty()) setOf(PickerKind.ALL) else types.mapNotNull(::kindOf).toSet()
        val kind = when {
            kinds.isEmpty() -> return null
            PickerKind.ALL in kinds || kinds.size > 1 -> PickerKind.ALL
            else -> kinds.single()
        }
        return PickerRequest(kind, allowMultiple)
    }

    fun kindOf(mime: String): PickerKind? {
        val m = mime.lowercase()
        return when {
            m == "*/*" || m == "*" -> PickerKind.ALL
            m.startsWith("image/") || m == "vnd.android.cursor.dir/image" -> PickerKind.IMAGES
            m.startsWith("video/") || m == "vnd.android.cursor.dir/video" -> PickerKind.VIDEOS
            else -> null
        }
    }

    private fun pathType(path: String?): String? = when {
        path == null -> null
        "/images/" in path -> "image/*"
        "/video/" in path -> "video/*"
        else -> null
    }

    fun clipMimeTypes(itemTypes: List<String>): List<String> = itemTypes.distinct().ifEmpty { listOf("image/*") }
}

val LaunchTargetSaver: androidx.compose.runtime.saveable.Saver<LaunchTarget?, Any> = androidx.compose.runtime.saveable.Saver(
    save = { target ->
        when (target) {
            is LaunchTarget.Media -> arrayListOf("m", target.id.toString())
            is LaunchTarget.External -> arrayListOf("e", target.uri, target.mimeType.orEmpty(), target.mediaStoreId?.toString().orEmpty())
            else -> null
        }
    },
    restore = { saved ->
        @Suppress("UNCHECKED_CAST")
        val parts = saved as List<String>
        when (parts.firstOrNull()) {
            "m" -> parts.getOrNull(1)?.toLongOrNull()?.let(LaunchTarget::Media)
            "e" -> LaunchTarget.External(parts[1], parts[2].ifEmpty { null }, parts[3].toLongOrNull())
            else -> null
        }
    },
)
