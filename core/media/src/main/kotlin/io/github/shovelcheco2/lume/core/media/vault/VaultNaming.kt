package io.github.shovelcheco2.lume.core.media.vault

import io.github.shovelcheco2.lume.core.media.actions.DuplicateNaming

object VaultNaming {
    /**
     * Names to restore [names] under in a folder already holding [taken]: the originals when none is in use,
     * otherwise the first free "name (n).ext" shared by all of them, so a Live Photo's still and video keep
     * matching names and pair again.
     */
    fun restoreNames(names: List<String>, taken: Collection<String>): List<String> {
        val used = taken.mapTo(HashSet()) { it.lowercase() }
        return if (names.none { it.lowercase() in used }) names else DuplicateNaming.nextNames(names, taken)
    }
}
