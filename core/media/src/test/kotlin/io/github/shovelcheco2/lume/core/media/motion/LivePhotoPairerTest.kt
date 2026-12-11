package io.github.shovelcheco2.lume.core.media.motion

import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.PairingCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePhotoPairerTest {
    private val t0 = 1_700_000_000_000L

    private fun still(id: Long, name: String, t: Long = t0, bucket: Long = 1, mime: String = "image/heic") =
        PairingCandidate(id, name, mime, MediaKind.IMAGE, t, bucket, null, null)

    private fun mov(id: Long, name: String, t: Long = t0, bucket: Long = 1, mime: String = "video/quicktime") =
        PairingCandidate(id, name, mime, MediaKind.VIDEO, t, bucket, null, null)

    @Test
    fun pairsSameNameSameFolderCloseTime() {
        val pairs = LivePhotoPairer.pair(
            listOf(still(1, "IMG_0001.HEIC"), mov(2, "IMG_0001.MOV", t0 + 1200), still(3, "IMG_0002.JPG", mime = "image/jpeg")),
        )
        assertEquals(mapOf(1L to 2L), pairs)
    }

    @Test
    fun nameMatchIsCaseInsensitive() {
        val pairs = LivePhotoPairer.pair(listOf(still(1, "img_0001.heic"), mov(2, "IMG_0001.mov")))
        assertEquals(mapOf(1L to 2L), pairs)
    }

    @Test
    fun differentFolderOrFarTimeDoesNotPair() {
        val pairs = LivePhotoPairer.pair(
            listOf(
                still(1, "IMG_0001.HEIC"), mov(2, "IMG_0001.MOV", bucket = 9),
                still(3, "IMG_0003.HEIC"), mov(4, "IMG_0003.MOV", t0 + 60_000),
            ),
        )
        assertTrue(pairs.isEmpty())
    }

    @Test
    fun wholeHourZoneShiftStillPairs() {
        val pairs = LivePhotoPairer.pair(listOf(still(1, "IMG_0001.HEIC"), mov(2, "IMG_0001.MOV", t0 + 3 * 3_600_000L + 500)))
        assertEquals(mapOf(1L to 2L), pairs)
    }

    @Test
    fun mp4AndNonQuickTimeVideosAreIgnored() {
        val pairs = LivePhotoPairer.pair(listOf(still(1, "IMG_0001.HEIC"), mov(2, "IMG_0001.MP4", mime = "video/mp4")))
        assertTrue(pairs.isEmpty())
    }

    @Test
    fun eachVideoPairsOnlyOnce() {
        val pairs = LivePhotoPairer.pair(
            listOf(
                still(1, "IMG_0001.HEIC", t0),
                still(2, "IMG_0001.JPG", t0 + 2000, mime = "image/jpeg"),
                mov(3, "IMG_0001.MOV", t0 + 100),
            ),
        )
        assertEquals(mapOf(1L to 3L), pairs)
    }
}
