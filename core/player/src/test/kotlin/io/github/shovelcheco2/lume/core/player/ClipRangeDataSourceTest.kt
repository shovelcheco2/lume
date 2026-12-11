package io.github.shovelcheco2.lume.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class ClipRangeDataSourceTest {
    private val unset = C.LENGTH_UNSET.toLong()

    @Test fun windowStartsOffsetBytesBeforeEnd() {
        assertEquals(ClipWindow(start = 700, length = 300), ClipWindow.of(1000, 300))
        assertEquals(ClipWindow(start = 0, length = 1000), ClipWindow.of(1000, 1000))
    }

    @Test(expected = IOException::class) fun offsetLargerThanFileIsRejected() {
        ClipWindow.of(1000, 1001)
    }

    @Test(expected = IOException::class) fun zeroOffsetIsRejected() {
        ClipWindow.of(1000, 0)
    }

    @Test fun mapsClipPositionsToFilePositions() {
        val w = ClipWindow(start = 700, length = 300)
        assertEquals(700L to 300L, w.map(0, unset))
        assertEquals(750L to 250L, w.map(50, unset))
        assertEquals(750L to 10L, w.map(50, 10))
        assertEquals(990L to 10L, w.map(290, 100))
        assertEquals(1000L to 0L, w.map(300, unset))
    }

    @Test(expected = IOException::class) fun positionPastClipIsRejected() {
        ClipWindow(start = 700, length = 300).map(301, unset)
    }

    @Test fun readsOnlyTheTrailer() {
        val file = ByteArray(1000) { (it % 251).toByte() }
        val source = ClipRangeDataSource(ByteArrayDataSource(file), offsetFromEnd = 300)
        val uri = Uri.parse("content://media/external/images/media/1")

        assertEquals(300L, source.open(DataSpec(uri)))
        assertArrayEquals(file.copyOfRange(700, 1000), source.readAll())
        source.close()

        assertEquals(20L, source.open(DataSpec(uri, 100, 20)))
        assertArrayEquals(file.copyOfRange(800, 820), source.readAll())
        source.close()
    }

    @Test fun trailerAwareSourceRoutesByFragment() {
        val file = ByteArray(1000) { (it % 251).toByte() }
        val plain = Uri.parse("content://media/external/images/media/7")
        val trailer = TrailerUri.encode(plain, 250)

        val source = TrailerAwareDataSource(ByteArrayDataSource(file))
        assertEquals(250L, source.open(DataSpec(trailer)))
        assertArrayEquals(file.copyOfRange(750, 1000), source.readAll())
        assertEquals(plain, source.uri)
        source.close()

        assertEquals(1000L, source.open(DataSpec(plain)))
        source.close()
    }

    @Test fun trailerUriRoundTrips() {
        val plain = Uri.parse("content://media/external/images/media/7")
        assertEquals(plain to 1234L, TrailerUri.decode(TrailerUri.encode(plain, 1234)))
        assertNull(TrailerUri.decode(plain))
        assertNull(TrailerUri.decode(Uri.parse("content://x/1#other")))
    }

    private fun androidx.media3.datasource.DataSource.readAll(): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(64)
        while (true) {
            val n = read(buf, 0, buf.size)
            if (n == C.RESULT_END_OF_INPUT) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
