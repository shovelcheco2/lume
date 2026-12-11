package io.github.shovelcheco2.lume.core.player

import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LumePlayerPoolTest {
    private val pool = LumePlayerPool(ApplicationProvider.getApplicationContext())

    @After fun tearDown() = pool.releaseAll()

    @Test fun sameKeyGetsSamePlayer() {
        assertSame(pool.acquire("a"), pool.acquire("a"))
        assertNotSame(pool.acquire("a"), pool.acquire("b"))
    }

    @Test fun releasedPlayerIsReusedClean() {
        val a = pool.acquire("a")
        a.repeatMode = Player.REPEAT_MODE_ONE
        a.volume = 0f
        pool.release("a")
        val b = pool.acquire("b")
        assertSame(a, b)
        assertEquals(Player.REPEAT_MODE_OFF, b.repeatMode)
        assertEquals(1f, b.volume)
    }

    @Test fun poolKeepsAtMostCapacityPlayers() {
        val keys = (0 until LumePlayerPool.CAPACITY + 2).toList()
        keys.forEach { pool.acquire(it) }
        assertEquals(LumePlayerPool.CAPACITY + 2, pool.size)
        keys.forEach { pool.release(it) }
        assertEquals(LumePlayerPool.CAPACITY, pool.size)
    }
}
