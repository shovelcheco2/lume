package io.github.shovelcheco2.lume.core.media.people

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FaceClustererTest {
    private val random = Random(7)

    /** A random unit "identity" and noisy samples of it; noise 0.35 keeps samples about 0.9 similar to the mean. */
    private fun identity(): FloatArray = FaceMath.normalize(FloatArray(128) { random.nextFloat() - 0.5f })

    private fun sample(of: FloatArray, noise: Float = 0.35f): FloatArray {
        val n = FaceMath.normalize(FloatArray(of.size) { random.nextFloat() - 0.5f })
        return FaceMath.normalize(FloatArray(of.size) { of[it] + n[it] * noise })
    }

    private var nextId = 1L
    private fun face(v: FloatArray, person: Long? = null, rejected: Long? = null, quality: Float = 0.9f) =
        FaceClusterer.Face(nextId++, v, quality, person, locked = false, rejectedPersonId = rejected)

    @Test
    fun separateIdentitiesBecomeSeparatePeople() {
        val a = identity()
        val b = identity()
        val faces = List(5) { face(sample(a)) } + List(4) { face(sample(b)) } + face(identity())
        val plan = FaceClusterer().plan(faces, emptyList())
        assertEquals(2, plan.created.size)
        val sizes = plan.created.map { it.size }.sorted()
        assertEquals(listOf(4, 5), sizes)
        val groupOfFirst = plan.created.first { faces[0].id in it }
        assertTrue("one identity per group", faces.take(5).all { it.id in groupOfFirst })
    }

    @Test
    fun tooFewFacesStayLoose() {
        val a = identity()
        val plan = FaceClusterer().plan(List(2) { face(sample(a)) }, emptyList())
        assertTrue(plan.isEmpty)
    }

    @Test
    fun newFaceJoinsExistingPersonButNotARejectedOne() {
        val a = identity()
        val members = List(4) { face(sample(a), person = 10) }
        val newcomer = face(sample(a))
        val refused = face(sample(a), rejected = 10)
        val plan = FaceClusterer().plan(members + newcomer + refused, listOf(FaceClusterer.Person(10, kept = true)))
        assertEquals(10L, plan.assign[newcomer.id])
        assertNull(plan.assign[refused.id])
    }

    @Test
    fun automaticTwinFoldsIntoNamedPersonNeverTheOtherWay() {
        val a = identity()
        val named = List(4) { face(sample(a, 0.2f), person = 1) }
        val twin = List(3) { face(sample(a, 0.2f), person = 2) }
        val plan = FaceClusterer().plan(
            named + twin,
            listOf(FaceClusterer.Person(1, kept = true), FaceClusterer.Person(2, kept = false)),
        )
        assertEquals(mapOf(2L to 1L), plan.merged)
    }

    @Test
    fun twoNamedPeopleAreNeverMerged() {
        val a = identity()
        val plan = FaceClusterer().plan(
            List(3) { face(sample(a, 0.2f), person = 1) } + List(3) { face(sample(a, 0.2f), person = 2) },
            listOf(FaceClusterer.Person(1, kept = true), FaceClusterer.Person(2, kept = true)),
        )
        assertTrue(plan.merged.isEmpty())
    }

    @Test
    fun lowQualityFacesAreIgnored() {
        val a = identity()
        val plan = FaceClusterer().plan(List(5) { face(sample(a), quality = 0.1f) }, emptyList())
        assertTrue(plan.isEmpty)
    }

    @Test
    fun embeddingRoundTrips() {
        val v = identity()
        assertArrayEquals(v, FaceMath.decode(FaceMath.encode(v)), 0f)
    }

    @Test
    fun alignmentRecoversARotatedScaledShift() {
        val angle = 0.3
        val scale = 2.5f
        val c = (cos(angle) * scale).toFloat()
        val s = (sin(angle) * scale).toFloat()
        val t = FaceAlign.TEMPLATE
        // Points in the photo = template pushed through a known transform; aligning must undo it.
        val photo = FloatArray(t.size)
        for (i in 0 until t.size / 2) {
            photo[2 * i] = c * t[2 * i] - s * t[2 * i + 1] + 300f
            photo[2 * i + 1] = s * t[2 * i] + c * t[2 * i + 1] + 120f
        }
        val m = FaceAlign.similarity(photo)!!
        for (i in 0 until t.size / 2) {
            val x = m[0] * photo[2 * i] + m[1] * photo[2 * i + 1] + m[2]
            val y = m[3] * photo[2 * i] + m[4] * photo[2 * i + 1] + m[5]
            assertEquals(t[2 * i], x, 1e-2f)
            assertEquals(t[2 * i + 1], y, 1e-2f)
        }
    }
}
