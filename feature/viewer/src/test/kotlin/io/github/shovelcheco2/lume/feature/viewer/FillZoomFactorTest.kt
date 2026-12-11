package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class FillZoomFactorTest {
    private val upright = IntSize(1080, 2400)
    private val sideways = IntSize(2400, 1080)

    @Test
    fun landscapePhotoUprightFillsHeight() {
        assertEquals(2.96f, fillZoomFactor(1080f, 810f, upright), 0.01f)
    }

    @Test
    fun portraitPhotoSidewaysFillsWidth() {
        assertEquals(2.96f, fillZoomFactor(810f, 1080f, sideways), 0.01f)
    }

    @Test
    fun landscapeVideoSidewaysFillsWidth() {
        assertEquals(1.25f, fillZoomFactor(1920f, 1080f, sideways), 0.01f)
    }

    @Test
    fun screenShapedContentGetsTwoX() {
        assertEquals(2f, fillZoomFactor(1080f, 2400f, upright), 0.001f)
    }
}
