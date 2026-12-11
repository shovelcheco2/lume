package io.github.shovelcheco2.lume.core.media.edit

import io.github.shovelcheco2.lume.core.media.actions.DuplicateNaming
import org.junit.Assert.assertEquals
import org.junit.Test

class EditOutputTest {

    @Test
    fun formatFollowsTheSourceWhenItCanBeEncoded() {
        assertEquals(EditOutput.JPEG, EditOutput.of("image/jpeg"))
        assertEquals(EditOutput.PNG, EditOutput.of("image/png"))
        assertEquals(EditOutput.WEBP, EditOutput.of("image/webp"))
        assertEquals(EditOutput.JPEG, EditOutput.of("image/heic"))
        assertEquals(EditOutput.JPEG, EditOutput.of("image/avif"))
    }

    @Test
    fun renameSwapsOnlyForeignExtensions() {
        assertEquals("IMG_0001.JPG", EditOutput.JPEG.rename("IMG_0001.JPG"))
        assertEquals("photo.jpeg", EditOutput.JPEG.rename("photo.jpeg"))
        assertEquals("IMG_0001.jpg", EditOutput.JPEG.rename("IMG_0001.HEIC"))
        assertEquals("scan.jpg", EditOutput.JPEG.rename("scan"))
        assertEquals("shot.png", EditOutput.PNG.rename("shot.png"))
    }

    @Test
    fun duplicateNameUsesTheOutputExtension() {
        val name = EditOutput.JPEG.rename("IMG_0001.HEIC")
        assertEquals("IMG_0001 (1).jpg", DuplicateNaming.nextNames(listOf(name), listOf("IMG_0001.HEIC")).first())
        assertEquals("IMG_0001 (2).jpg", DuplicateNaming.nextNames(listOf(name), listOf("img_0001 (1).JPG")).first())
    }
}
