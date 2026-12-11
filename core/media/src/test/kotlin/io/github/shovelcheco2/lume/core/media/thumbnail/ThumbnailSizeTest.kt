package io.github.shovelcheco2.lume.core.media.thumbnail

import coil3.size.Scale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailSizeTest {
    @Test
    fun squareImageAsksForTheCellBucket() {
        assertEquals(512, thumbnailRequestSide(422, 422, Scale.FILL, 3000, 3000))
        assertEquals(192, thumbnailRequestSide(97, 97, Scale.FILL, 3000, 3000))
    }

    @Test
    fun croppedTallImageAsksForEnoughThatTheShortSideCoversTheCell() {
        // A 1268x2756 screenshot in a 422 px cell: the short side must reach 422, so the long side ~917.
        val side = thumbnailRequestSide(422, 422, Scale.FILL, 1268, 2756)
        assertTrue(side * 1268f / 2756 >= 422)
    }

    @Test
    fun fittedImageOnlyNeedsTheLongSide() {
        assertEquals(512, thumbnailRequestSide(422, 422, Scale.FIT, 1268, 2756))
    }

    @Test
    fun unknownDimensionsFallBackToTheCell() {
        assertEquals(512, thumbnailRequestSide(422, 422, Scale.FILL, 0, 0))
    }

    @Test
    fun panoramasStopAtTheCap() {
        assertEquals(2048, thumbnailRequestSide(422, 422, Scale.FILL, 20000, 1000))
    }

    @Test
    fun coverageOfAProviderThumbnail() {
        // MediaProvider's ~512 px preview of a 9:20 screenshot leaves a 422 px cell upscaled.
        assertTrue(thumbnailCoverage(253, 551, 422, 422, Scale.FILL) < 0.9f)
        assertTrue(thumbnailCoverage(571, 428, 422, 422, Scale.FILL) >= 1f)
        assertTrue(thumbnailCoverage(253, 551, 422, 422, Scale.FIT) >= 1f)
    }

    @Test
    fun onlySoftThumbnailsOfLargerOriginalsAskForASharpDecode() {
        assertTrue(needsSharperDecode(1268, 2756, 253, 551, 422, 422, Scale.FILL))
        assertFalse(needsSharperDecode(1268, 2756, 253, 551, 422, 422, Scale.FIT))
        assertFalse(needsSharperDecode(1268, 2756, 422, 917, 422, 422, Scale.FILL))
        assertFalse(needsSharperDecode(300, 600, 253, 506, 422, 422, Scale.FILL))
        assertFalse(needsSharperDecode(0, 0, 253, 551, 422, 422, Scale.FILL))
        assertFalse(needsSharperDecode(1268, 2756, 253, 551, 0, 0, Scale.FILL))
    }
}
