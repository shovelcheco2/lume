package io.github.shovelcheco2.lume.core.media.sync

import io.github.shovelcheco2.lume.core.database.model.MediaKind.IMAGE
import io.github.shovelcheco2.lume.core.database.model.MediaKind.VIDEO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFlagsTest {
    @Test
    fun screenshotsByFolderOrName() {
        assertTrue(MediaFlags.isScreenshot(IMAGE, "Pictures/Screenshots/", "Screenshots", "a.png"))
        assertTrue(MediaFlags.isScreenshot(IMAGE, "DCIM/Screenshots/", "Screenshots", "a.jpg"))
        assertTrue(MediaFlags.isScreenshot(IMAGE, "Pictures/Capturas de tela/", null, "a.png"))
        assertTrue(MediaFlags.isScreenshot(IMAGE, "Download/", "Download", "Screenshot_20240101-101010.png"))
        assertFalse(MediaFlags.isScreenshot(IMAGE, "DCIM/Camera/", "Camera", "IMG_1.jpg"))
        assertFalse("videos are never screenshots", MediaFlags.isScreenshot(VIDEO, "DCIM/Screenshots/", "Screenshots", "a.mp4"))
    }

    @Test
    fun screenRecordingsByFolderOrName() {
        assertTrue(MediaFlags.isScreenRecording(VIDEO, "DCIM/ScreenRecorder/", "ScreenRecorder", "a.mp4"))
        assertTrue(MediaFlags.isScreenRecording(VIDEO, "DCIM/Screen recordings/", "Screen recordings", "a.mp4"))
        assertTrue(MediaFlags.isScreenRecording(VIDEO, "Movies/Gravações de tela/", null, "a.mp4"))
        assertTrue(MediaFlags.isScreenRecording(VIDEO, "Movies/", "Movies", "Screen_Recording_20240101.mp4"))
        assertFalse(MediaFlags.isScreenRecording(VIDEO, "DCIM/Camera/", "Camera", "VID_1.mp4"))
        assertFalse(MediaFlags.isScreenRecording(IMAGE, "DCIM/ScreenRecorder/", "ScreenRecorder", "a.jpg"))
    }

    @Test
    fun normalizeDropsAccentsAndSeparators() {
        assertEquals("gravacoesdetela", MediaFlags.normalize("Gravações de_tela"))
    }
}
