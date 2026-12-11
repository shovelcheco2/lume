package io.github.shovelcheco2.lume.core.media.memories.generator

import io.github.shovelcheco2.lume.core.database.model.MemoryEntity
import io.github.shovelcheco2.lume.core.media.memories.MemoryCodec
import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryEdit
import io.github.shovelcheco2.lume.core.media.memories.MemoryFeedback
import io.github.shovelcheco2.lume.core.media.memories.MemoryKind

data class MemoryWrite(val memory: MemoryEntity, val items: List<Long>?)

data class MergePlan(val inserts: List<MemoryWrite>, val updates: List<MemoryWrite>, val deletes: List<Long>)

/**
 * Reconciles a run with the stored memories by key. What the user edited stays; memories the run no longer
 * produces are deleted unless they are favorites, edited, made by the user, or carry feedback (which later runs
 * need to keep honouring).
 */
object MemoryMerge {

    fun merge(existing: List<MemoryEntity>, planned: List<PlannedMemory>, now: Long): MergePlan {
        val byKey = existing.associateBy { it.key }
        val inserts = ArrayList<MemoryWrite>()
        val updates = ArrayList<MemoryWrite>()
        for (p in planned) {
            val old = byKey[p.key]
            if (old == null) {
                inserts += MemoryWrite(
                    MemoryEntity(
                        key = p.key,
                        kind = p.kind.name,
                        subject = p.subject,
                        title = p.title,
                        subtitle = p.subtitle,
                        fromDay = p.fromDay,
                        toDay = p.toDay,
                        startDate = p.startDate,
                        endDate = p.endDate,
                        coverId = p.coverId,
                        keyIds = MemoryCodec.encodeIds(p.keyIds),
                        music = null,
                        look = p.look.name,
                        duration = MemoryDuration.Medium.name,
                        fullVideos = null,
                        score = p.score,
                        createdAt = now,
                        generatedAt = now,
                    ),
                    p.itemIds,
                )
                continue
            }
            if (old.feedback == MemoryFeedback.Never.ordinal) continue
            val edits = MemoryEdit.fromBits(old.editedFlags)
            val keepItems = MemoryEdit.Items in edits
            updates += MemoryWrite(
                old.copy(
                    kind = p.kind.name,
                    subject = p.subject,
                    title = if (MemoryEdit.Title in edits) old.title else p.title,
                    subtitle = if (MemoryEdit.Subtitle in edits) old.subtitle else p.subtitle,
                    fromDay = if (keepItems) old.fromDay else p.fromDay,
                    toDay = if (keepItems) old.toDay else p.toDay,
                    startDate = if (keepItems) old.startDate else p.startDate,
                    endDate = if (keepItems) old.endDate else p.endDate,
                    coverId = if (MemoryEdit.Cover in edits) old.coverId else p.coverId,
                    keyIds = if (keepItems) old.keyIds else MemoryCodec.encodeIds(p.keyIds),
                    look = if (MemoryEdit.Look in edits) old.look else p.look.name,
                    score = p.score,
                    generatedAt = now,
                ),
                if (keepItems) null else p.itemIds,
            )
        }
        val plannedKeys = planned.mapTo(HashSet()) { it.key }
        val deletes = existing.filter { e ->
            e.key !in plannedKeys &&
                e.kind != MemoryKind.Custom.name &&
                !e.isFavorite &&
                e.editedFlags == 0 &&
                e.feedback == MemoryFeedback.None.ordinal
        }.map { it.id }
        return MergePlan(inserts, updates, deletes)
    }

    fun signals(existing: List<MemoryEntity>): List<FeedbackSignal> = existing
        .filter { it.feedback != MemoryFeedback.None.ordinal }
        .map {
            FeedbackSignal(
                key = it.key,
                kind = MemoryCodec.enumOr(it.kind, MemoryKind.Custom),
                subject = it.subject,
                feedback = MemoryFeedback.entries.getOrElse(it.feedback) { MemoryFeedback.None },
            )
        }
}
