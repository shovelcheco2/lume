package io.github.shovelcheco2.lume.core.media.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OriginalBackupsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val info = OriginalInfo("IMG_0001.HEIC", "image/heic", 1_700_000_000_000)

    @Test
    fun keepsTheFirstOriginalOnly() {
        val backups = OriginalBackups(tmp.newFolder("originals"))
        assertFalse(backups.has(7))
        assertTrue(backups.keep(7, info) { it.write(byteArrayOf(1, 2, 3)) })
        assertFalse("a second save must not replace the original", backups.keep(7, info) { it.write(byteArrayOf(9)) })
        assertArrayEquals(byteArrayOf(1, 2, 3), backups.file(7).readBytes())
        assertEquals(info, backups.info(7))
        assertEquals(setOf(7L), backups.ids())
    }

    @Test
    fun failedCopyLeavesNothingBehind() {
        val dir = tmp.newFolder("originals")
        val backups = OriginalBackups(dir)
        runCatching { backups.keep(3, info) { it.write(1); error("read failed") } }
        assertFalse(backups.has(3))
        assertNull(backups.info(3))
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun removeForgetsTheOriginal() {
        val backups = OriginalBackups(tmp.newFolder("originals"))
        backups.keep(5, info) { it.write(4) }
        backups.remove(5)
        assertFalse(backups.has(5))
        assertTrue(backups.ids().isEmpty())
    }
}
