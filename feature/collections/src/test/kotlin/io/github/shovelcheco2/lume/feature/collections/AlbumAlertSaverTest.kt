package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumAlertSaverTest {
    private val scope = SaverScope { true }

    private fun roundTrip(alert: AlbumAlert?): AlbumAlert? {
        val saved = with(AlbumAlertSaver) { scope.save(alert) }
        return saved?.let(AlbumAlertSaver::restore)
    }

    @Test
    fun everyAlertSurvivesARoundTrip() {
        val alerts = listOf(
            null,
            AlbumAlert.NewAlbum(),
            AlbumAlert.NewAlbum(parentFolderId = 7L),
            AlbumAlert.NewFolder(),
            AlbumAlert.NewFolder(parentFolderId = Long.MAX_VALUE),
            AlbumAlert.Rename(42L, "Férias", folder = false),
            AlbumAlert.Rename(43L, "Pasta", folder = true),
            AlbumAlert.Delete(44L, "Antigo", folder = false),
        )
        alerts.forEach { assertEquals(it, roundTrip(it)) }
    }

    @Test
    fun numbersComeBackWhateverTheirBoxedType() {
        assertEquals(AlbumAlert.Rename(5L, "a", false), restoreAlbumAlert(listOf(3L, 5, "a", false)))
        assertEquals(AlbumAlert.Delete(5L, "a", true), restoreAlbumAlert(listOf(4.toShort(), 5L, "a", true)))
        assertEquals(AlbumAlert.NewAlbum(9L), restoreAlbumAlert(listOf(1L, 9)))
        assertEquals(AlbumAlert.NewFolder(null), restoreAlbumAlert(listOf(2, null)))
        assertEquals(AlbumAlert.NewAlbum(null), restoreAlbumAlert(arrayListOf<Any?>(1L)))
    }

    @Test
    fun foreignValuesRestoreAsNoAlert() {
        assertNull(restoreAlbumAlert(listOf(1234567890123L, 99L)))
        assertNull(restoreAlbumAlert(emptyList<Any>()))
        assertNull(restoreAlbumAlert(listOf("x")))
        assertNull(restoreAlbumAlert(listOf(3, 1L, 2)))
        assertNull(restoreAlbumAlert(longArrayOf(1, 2)))
        assertNull(restoreAlbumAlert("text"))
        assertNull(restoreAlbumAlert(null))
    }
}
