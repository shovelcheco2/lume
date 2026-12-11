package io.github.shovelcheco2.lume.core.media.people

internal class FaceClusterer(private val config: Config = Config()) {

    /**
     * Calibrated on MobileFaceNet with aligned portraits: different people stayed under 0.25, the same person sat
     * around 0.8 against the group's mean.
     */
    data class Config(
        val assign: Float = 0.45f,
        val link: Float = 0.45f,
        val merge: Float = 0.55f,
        val minCluster: Int = 3,
        val minQuality: Float = 0.25f,
        val maxPool: Int = 6000,
    )

    class Face(
        val id: Long,
        val vector: FloatArray,
        val quality: Float,
        val personId: Long?,
        val locked: Boolean,
        val rejectedPersonId: Long?,
    )

    class Person(
        val id: Long,
        val kept: Boolean,
    )

    data class Plan(
        val assign: Map<Long, Long>,
        val created: List<List<Long>>,
        val merged: Map<Long, Long>,
    ) {
        val isEmpty: Boolean get() = assign.isEmpty() && created.isEmpty() && merged.isEmpty()
    }

    fun plan(faces: List<Face>, persons: List<Person>): Plan {
        val known = persons.associateBy { it.id }
        val members = HashMap<Long, MutableList<FloatArray>>()
        for (f in faces) if (f.personId != null && f.personId in known) members.getOrPut(f.personId) { ArrayList() } += f.vector
        val centroids = HashMap<Long, FloatArray>()
        for ((id, vs) in members) FaceMath.centroid(vs)?.let { centroids[id] = it }

        val assign = HashMap<Long, Long>()
        val loose = ArrayList<Face>()
        for (f in faces) {
            if (f.personId != null && f.personId in known) continue
            if (f.quality < config.minQuality) continue
            val best = closest(f.vector, centroids, exclude = f.rejectedPersonId)
            if (best != null && best.second >= config.assign) assign[f.id] = best.first else loose += f
        }

        val created = ArrayList<List<Long>>()
        for (cluster in cluster(loose.sortedByDescending { it.quality }.take(config.maxPool))) {
            if (cluster.size < config.minCluster) continue
            val mean = FaceMath.centroid(cluster.map { it.vector }) ?: continue
            val near = closest(mean, centroids, exclude = null)
            if (near != null && near.second >= config.merge) {
                for (f in cluster) if (f.rejectedPersonId != near.first) assign[f.id] = near.first
            } else {
                created += cluster.map { it.id }
            }
        }

        return Plan(assign, created, mergePlan(persons, members, centroids))
    }

    private fun cluster(pool: List<Face>): List<List<Face>> {
        if (pool.isEmpty()) return emptyList()
        val sums = ArrayList<FloatArray>()
        val means = ArrayList<FloatArray>()
        for (f in pool) {
            var best = -1
            var bestSim = config.link
            for (i in means.indices) {
                val s = FaceMath.dot(f.vector, means[i])
                if (s >= bestSim) { bestSim = s; best = i }
            }
            if (best < 0) {
                sums += f.vector.copyOf()
                means += f.vector.copyOf()
            } else {
                val sum = sums[best]
                for (k in sum.indices) sum[k] += f.vector[k]
                means[best] = FaceMath.normalize(sum.copyOf())
            }
        }
        val groups = List(means.size) { ArrayList<Face>() }
        for (f in pool) {
            var best = -1
            var bestSim = config.link
            for (i in means.indices) {
                val s = FaceMath.dot(f.vector, means[i])
                if (s >= bestSim) { bestSim = s; best = i }
            }
            if (best >= 0) groups[best] += f
        }
        return groups.filter { it.isNotEmpty() }
    }

    private fun mergePlan(
        persons: List<Person>,
        members: Map<Long, List<FloatArray>>,
        centroids: Map<Long, FloatArray>,
    ): Map<Long, Long> {
        val merged = HashMap<Long, Long>()
        // Larger groups absorb smaller ones; kept groups first so a named person absorbs its automatic twin.
        val order = persons.filter { it.id in centroids }
            .sortedWith(compareByDescending<Person> { it.kept }.thenByDescending { members[it.id]?.size ?: 0 })
        for ((i, target) in order.withIndex()) {
            if (target.id in merged) continue
            val tc = centroids.getValue(target.id)
            for (j in i + 1 until order.size) {
                val other = order[j]
                if (other.kept || other.id in merged) continue
                if (FaceMath.dot(tc, centroids.getValue(other.id)) >= config.merge) merged[other.id] = target.id
            }
        }
        return merged
    }

    private fun closest(v: FloatArray, centroids: Map<Long, FloatArray>, exclude: Long?): Pair<Long, Float>? {
        var bestId = 0L
        var bestSim = Float.NEGATIVE_INFINITY
        for ((id, c) in centroids) {
            if (id == exclude) continue
            val s = FaceMath.dot(v, c)
            if (s > bestSim) { bestSim = s; bestId = id }
        }
        return if (bestSim == Float.NEGATIVE_INFINITY) null else bestId to bestSim
    }
}
