package io.github.shovelcheco2.lume.feature.collections

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection
import io.github.shovelcheco2.lume.core.media.collections.SectionState
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.library.MediaImageRenderer
import java.time.LocalDate
import java.time.ZoneOffset

private val palette = listOf(
    Color(0xFF6FA8DC) to Color(0xFF2E5C8A),
    Color(0xFFF6B26B) to Color(0xFFB45F06),
    Color(0xFF93C47D) to Color(0xFF38761D),
    Color(0xFFE06666) to Color(0xFF85200C),
    Color(0xFFB4A7D6) to Color(0xFF4C3B8A),
    Color(0xFFFFD966) to Color(0xFFBF9000),
    Color(0xFF76A5AF) to Color(0xFF134F5C),
    Color(0xFFD5A6BD) to Color(0xFF741B47),
)

val FakeImage: MediaImageRenderer = { item, _, modifier ->
    val (light, dark) = palette[(item.id % palette.size).toInt()]
    Box(
        modifier.drawBehind {
            drawRect(Brush.verticalGradient(listOf(light, dark)))
            val s = (item.id % 5).toFloat()
            drawCircle(
                Color.White.copy(alpha = 0.55f),
                radius = size.minDimension * (0.1f + 0.03f * s),
                center = Offset(size.width * (0.25f + 0.12f * s), size.height * 0.3f),
            )
            drawRect(Color.Black.copy(alpha = 0.25f), topLeft = Offset(0f, size.height * (0.62f + 0.04f * s)))
        },
    )
}

fun fakeItems(count: Int = 120): List<MediaItem> {
    val last = LocalDate.of(2026, 11, 30)
    return List(count) { i ->
        val date = last.minusDays((count - 1 - i).toLong())
        val t = date.atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val id = i.toLong() + 1
        val video = i % 11 == 4
        MediaItem(
            id = id,
            volume = "external_primary",
            uri = Uri.parse("content://media/external/images/media/$id"),
            displayName = "IMG_$id.jpg",
            mimeType = if (video) "video/mp4" else "image/jpeg",
            type = if (video) MediaType.VIDEO else MediaType.IMAGE,
            dateTaken = t,
            localDay = date.year * 10000 + date.monthValue * 100 + date.dayOfMonth,
            dateModified = t,
            width = 4032,
            height = 3024,
            orientation = 0,
            durationMs = if (video) 12_000 else 0,
            sizeBytes = 1,
            bucketId = 1,
            bucketName = "Camera",
            relativePath = "DCIM/Camera/",
            isFavorite = i % 13 == 2,
            isTrashed = false,
            isHidden = false,
            motionPhoto = null,
            livePhotoVideo = null,
        )
    }
}

val FakeItems = fakeItems()

private fun item(id: Long) = FakeItems[(id.toInt() - 1).mod(FakeItems.size)]

private fun day(d: LocalDate) = d.year * 10000 + d.monthValue * 100 + d.dayOfMonth

fun fakeCollectionsUi(collapsed: Set<CollectionSection> = emptySet()): CollectionsUiState {
    val smart = { c: SmartCollection, cover: Long, count: Int ->
        CollectionTile(CollectionRef.Smart(c).key, TileKind.SMART, smart = c, cover = item(cover), count = count, pinned = true)
    }
    val album = { id: Long, title: String, cover: Long?, count: Int ->
        CollectionTile(
            CollectionRef.Album(id).key, TileKind.USER_ALBUM, title = title,
            cover = cover?.let(::item), count = count, albumId = id,
        )
    }
    val device = { bucket: Long, title: String, cover: Long, count: Int ->
        CollectionTile(CollectionRef.Device(bucket).key, TileKind.DEVICE_ALBUM, title = title, cover = item(cover), count = count)
    }
    val today = LocalDate.of(2026, 11, 30)
    return CollectionsUiState(
        sections = CollectionSection.entries.map { SectionState(it, collapsed = it in collapsed) },
        pinned = listOf(
            smart(SmartCollection.FAVORITES, 3, 12),
            smart(SmartCollection.SCREENSHOTS, 41, 230),
            CollectionTile(CollectionsViewModel.MAP_KEY, TileKind.MAP, enabled = false),
        ),
        albums = listOf(
            album(1, "Pp", null, 0),
            album(2, "Idle", 52, 18),
            album(3, "Paris 2025 (eu)", 77, 64),
            device(10, "WhatsApp Images", 90, 812),
        ),
        featured = listOf(item(5), item(18), item(33), item(47)),
        recentDays = listOf(0L, 7L, 17L, 30L).mapIndexed { i, back ->
            val d = today.minusDays(back)
            CollectionTile(DetailKeys.day(day(d)), TileKind.DAY, cover = item(110L - i * 9), count = 4 + i, day = day(d))
        },
        trips = listOf(
            CollectionTile(CollectionRef.TripRef(20251219, 20251224).key, TileKind.TRIP, title = "Guarapari", cover = item(60), count = 48, day = 20251219),
            CollectionTile(CollectionRef.TripRef(20250710, 20250714).key, TileKind.TRIP, title = "Petrolina", cover = item(22), count = 31, day = 20250710),
            CollectionTile(CollectionRef.TripRef(20250301, 20250303).key, TileKind.TRIP, title = "Petrolina", cover = item(14), count = 12, day = 20250301),
        ),
        mediaTypes = SmartCollection.MEDIA_TYPES.map { CollectionPill(it, count = 10) },
        utilities = listOf(
            CollectionPill(SmartCollection.FAVORITES, count = 12),
            CollectionPill(SmartCollection.HIDDEN, count = 3, locked = true),
            CollectionPill(SmartCollection.RECENTLY_DELETED, count = 8, locked = true),
            CollectionPill(null, CollectionPill.Extra.DUPLICATES, enabled = false),
            CollectionPill(SmartCollection.IMPORTS, count = 40),
            CollectionPill(SmartCollection.NOT_IN_ANY_ALBUM, count = 900),
            CollectionPill(null, CollectionPill.Extra.MAP, enabled = false),
        ),
        syncPending = 1,
        profile = ProfileUi(name = "Vinicius Pacheco", photos = 5815, videos = 324),
    )
}

@Composable
fun WithFakeImages(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMediaImage provides FakeImage, content = content)
}
