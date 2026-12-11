package io.github.shovelcheco2.lume.core.media.people

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MergeTargetTest {
    private fun person(id: Long, name: String? = null) = Person(id, name, false, false, false, 5, null)

    @Test
    fun namedPersonWinsOverFirstPicked() {
        val all = listOf(person(1), person(2, "Ana"), person(3))
        assertEquals(2L, mergeTarget(listOf(1, 2, 3), all))
    }

    @Test
    fun firstNamedPickedWinsAmongSeveral() {
        val all = listOf(person(1, "Ana"), person(2, "Bia"))
        assertEquals(2L, mergeTarget(listOf(2, 1), all))
    }

    @Test
    fun noNamesKeepsFirstPicked() {
        val all = listOf(person(1), person(2))
        assertEquals(2L, mergeTarget(listOf(2, 1), all))
    }

    @Test
    fun unknownIdsAreIgnored() {
        assertNull(mergeTarget(listOf(9), listOf(person(1))))
    }
}
