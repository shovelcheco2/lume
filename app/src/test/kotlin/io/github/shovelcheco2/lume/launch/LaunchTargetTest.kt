package io.github.shovelcheco2.lume.launch

import io.github.shovelcheco2.lume.feature.collections.PickerKind
import io.github.shovelcheco2.lume.feature.collections.PickerRequest
import io.github.shovelcheco2.lume.widget.FeaturedCandidate
import io.github.shovelcheco2.lume.widget.FeaturedRotation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchTargetTest {
    private val view = "android.intent.action.VIEW"

    @Test fun shortcutLinksRoundTrip() {
        AppShortcut.entries.forEach { shortcut ->
            val link = LaunchLinks.shortcut(shortcut)
            assertEquals(
                LaunchTarget.Shortcut(shortcut),
                LaunchLinks.parse(view, link, "lume", "shortcut", listOf(shortcut.id), null),
            )
        }
        assertNull(LaunchLinks.parse(view, "lume://shortcut/nope", "lume", "shortcut", listOf("nope"), null))
    }

    @Test fun widgetLinks() {
        assertEquals("lume://widget/media/42", LaunchLinks.media(42))
        assertEquals(LaunchTarget.Media(42), LaunchLinks.parse(view, "lume://widget/media/42", "lume", "widget", listOf("media", "42"), null))
        assertEquals(LaunchTarget.Memory(7), LaunchLinks.parse(view, "lume://widget/memory/7", "lume", "widget", listOf("memory", "7"), null))
        assertNull(LaunchLinks.parse(view, "lume://widget/memory/x", "lume", "widget", listOf("memory", "x"), null))
    }

    @Test fun debugLinksAreLeftToNavigation() {
        assertNull(LaunchLinks.parse(view, "lume://debug/catalog", "lume", "debug", listOf("catalog"), null))
    }

    @Test fun mediaStoreUriKeepsItsId() {
        val uri = "content://media/external/images/media/1234"
        assertEquals(
            LaunchTarget.External(uri, "image/jpeg", 1234),
            LaunchLinks.parse(view, uri, "content", "media", listOf("external", "images", "media", "1234"), "image/jpeg"),
        )
    }

    @Test fun otherProvidersOpenStandalone() {
        val uri = "content://com.android.externalstorage.documents/document/primary%3ADCIM%2Fa.jpg"
        assertEquals(
            LaunchTarget.External(uri, "image/jpeg", null),
            LaunchLinks.parse(view, uri, "content", "com.android.externalstorage.documents", listOf("document", "primary:DCIM/a.jpg"), "image/jpeg"),
        )
        assertNull(LaunchLinks.mediaStoreId("content", "media", listOf("picker", "0", "com.android.providers.media.photopicker", "media", "5")))
        assertEquals(
            LaunchTarget.External("file:///sdcard/a.mp4", "video/mp4", null),
            LaunchLinks.parse(view, "file:///sdcard/a.mp4", "file", null, listOf("sdcard", "a.mp4"), "video/mp4"),
        )
    }

    @Test fun nonMediaAndOtherActionsAreIgnored() {
        assertNull(LaunchLinks.parse(view, "content://x/a.pdf", "content", "x", listOf("a.pdf"), "application/pdf"))
        assertNull(LaunchLinks.parse(view, "https://example.com/a.jpg", "https", "example.com", listOf("a.jpg"), "image/jpeg"))
        assertNull(LaunchLinks.parse("android.intent.action.SEND", "content://media/external/images/media/1", "content", "media", listOf("external", "images", "media", "1"), "image/jpeg"))
    }

    @Test fun getContentKinds() {
        val get = "android.intent.action.GET_CONTENT"
        assertEquals(PickerRequest(PickerKind.IMAGES, false), PickerIntents.request(get, "image/*", null, false))
        assertEquals(PickerRequest(PickerKind.VIDEOS, true), PickerIntents.request(get, "video/mp4", null, true))
        assertEquals(PickerRequest(PickerKind.ALL, false), PickerIntents.request(get, "*/*", listOf("image/*", "video/*"), false))
        assertEquals(PickerRequest(PickerKind.IMAGES, false), PickerIntents.request(get, "*/*", listOf("image/png", "application/pdf"), false))
        assertNull(PickerIntents.request(get, "*/*", listOf("application/pdf"), false))
        assertNull(PickerIntents.request("android.intent.action.SEND", "image/*", null, false))
    }

    @Test fun pickReadsTheMediaStoreDirectory() {
        val pick = "android.intent.action.PICK"
        assertEquals(PickerRequest(PickerKind.IMAGES, false), PickerIntents.request(pick, "vnd.android.cursor.dir/image", null, false))
        assertEquals(PickerRequest(PickerKind.VIDEOS, false), PickerIntents.request(pick, null, null, false, "/external/video/media"))
        assertEquals(PickerRequest(PickerKind.ALL, false), PickerIntents.request(pick, null, null, false, null))
    }

    @Test fun clipTypesAreDistinct() {
        assertEquals(listOf("image/jpeg", "video/mp4"), PickerIntents.clipMimeTypes(listOf("image/jpeg", "video/mp4", "image/jpeg")))
    }

    @Test fun rotationStaysWithinPeriodAndAdvances() {
        val list = listOf(FeaturedCandidate(1), FeaturedCandidate(2), FeaturedCandidate(3))
        val hour = FeaturedRotation.PERIOD_MS
        assertEquals(1L, FeaturedRotation.pick(list, 0)?.mediaId)
        assertEquals(1L, FeaturedRotation.pick(list, hour - 1)?.mediaId)
        assertEquals(2L, FeaturedRotation.pick(list, hour)?.mediaId)
        assertEquals(1L, FeaturedRotation.pick(list, 3 * hour)?.mediaId)
        assertNull(FeaturedRotation.pick(emptyList(), 0))
    }

    @Test fun mergePutsMemoriesFirstWithoutRepeats() {
        val merged = FeaturedRotation.merge(
            memories = listOf(FeaturedCandidate(5, memoryId = 1, title = "Neste Dia")),
            featured = listOf(FeaturedCandidate(5), FeaturedCandidate(6)),
        )
        assertEquals(listOf(5L, 6L), merged.map { it.mediaId })
        assertEquals(1L, merged.first().memoryId)
    }
}
