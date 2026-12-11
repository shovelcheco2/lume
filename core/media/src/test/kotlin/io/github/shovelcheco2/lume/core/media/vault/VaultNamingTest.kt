package io.github.shovelcheco2.lume.core.media.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class VaultNamingTest {
    @Test
    fun keepsTheOriginalNameWhenFree() {
        assertEquals(listOf("IMG_1.jpg"), VaultNaming.restoreNames(listOf("IMG_1.jpg"), listOf("IMG_2.jpg")))
    }

    @Test
    fun numbersOnCollisionIgnoringCase() {
        assertEquals(listOf("IMG_1 (2).jpg"), VaultNaming.restoreNames(listOf("IMG_1.jpg"), listOf("img_1.JPG", "IMG_1 (1).jpg")))
    }

    @Test
    fun aPairSharesOneNumber() {
        assertEquals(
            listOf("A (1).HEIC", "A (1).MOV"),
            VaultNaming.restoreNames(listOf("A.HEIC", "A.MOV"), listOf("A.MOV")),
        )
    }

    @Test
    fun fileNamesUseTheMimeType() {
        assertEquals("7.jpg", VaultFiles.fileName(7, "image/jpeg", "x.JPEG"))
        assertEquals("8.mov", VaultFiles.fileName(8, "video/quicktime", "x.MOV"))
        assertEquals("9.raw", VaultFiles.fileName(9, "application/octet-stream", "x.RAW"))
        assertEquals("10.bin", VaultFiles.fileName(10, "", "noext"))
    }
}
