package io.github.shovelcheco2.lume.core.media.actions

import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicateNamingTest {
    @Test fun firstCopyGetsOne() {
        assertEquals(listOf("IMG_1234 (1).jpg"), DuplicateNaming.nextNames(listOf("IMG_1234.jpg"), listOf("IMG_1234.jpg")))
    }

    @Test fun skipsNumbersAlreadyTakenIgnoringCase() {
        val taken = listOf("IMG_1234.jpg", "img_1234 (1).JPG", "IMG_1234 (2).jpg")
        assertEquals(listOf("IMG_1234 (3).jpg"), DuplicateNaming.nextNames(listOf("IMG_1234.jpg"), taken))
    }

    @Test fun duplicatingACopyNumbersFromTheRoot() {
        val taken = listOf("IMG_1234.jpg", "IMG_1234 (1).jpg")
        assertEquals(listOf("IMG_1234 (2).jpg"), DuplicateNaming.nextNames(listOf("IMG_1234 (1).jpg"), taken))
    }

    @Test fun livePhotoPartsShareOneFreeNumber() {
        val taken = listOf("IMG_0001.HEIC", "IMG_0001.MOV", "IMG_0001 (1).MOV")
        assertEquals(
            listOf("IMG_0001 (2).HEIC", "IMG_0001 (2).MOV"),
            DuplicateNaming.nextNames(listOf("IMG_0001.HEIC", "IMG_0001.MOV"), taken),
        )
    }

    @Test fun nameWithoutExtension() {
        assertEquals(listOf("scan (1)"), DuplicateNaming.nextNames(listOf("scan"), emptyList()))
    }

    @Test fun keepsAllowedFolder() {
        assertEquals("DCIM/Camera/", DuplicateNaming.folder("DCIM/Camera/", isVideo = false))
        assertEquals("Pictures/Screenshots/", DuplicateNaming.folder("Pictures/Screenshots", isVideo = false))
        assertEquals("Movies/Clips/", DuplicateNaming.folder("Movies/Clips/", isVideo = true))
    }

    @Test fun fallsBackWhenFolderNotAllowedForType() {
        assertEquals("Pictures/", DuplicateNaming.folder("Download/", isVideo = false))
        assertEquals("Pictures/", DuplicateNaming.folder("Movies/", isVideo = false))
        assertEquals("Movies/", DuplicateNaming.folder(null, isVideo = true))
    }

    @Test fun specKeepsCaptureDateAndType() {
        val spec = DuplicateNaming.spec("IMG_1 (1).jpg", "image/jpeg", "DCIM/Camera/", isVideo = false, dateTaken = 1_700_000_000_000)
        assertEquals(DuplicateSpec("IMG_1 (1).jpg", "image/jpeg", "DCIM/Camera/", 1_700_000_000_000), spec)
    }
}
