package io.github.shovelcheco2.lume.core.media.sync

import io.github.shovelcheco2.lume.core.database.model.MediaKind
import java.text.Normalizer

object MediaFlags {

    fun isScreenshot(mediaType: Int, relativePath: String?, bucketName: String?, displayName: String): Boolean {
        if (mediaType != MediaKind.IMAGE) return false
        return matchesFolder(relativePath, bucketName, SCREENSHOT_FOLDERS) ||
            normalize(displayName).startsWith("screenshot")
    }

    fun isScreenRecording(mediaType: Int, relativePath: String?, bucketName: String?, displayName: String): Boolean {
        if (mediaType != MediaKind.VIDEO) return false
        val name = normalize(displayName)
        return matchesFolder(relativePath, bucketName, RECORDING_FOLDERS) ||
            RECORDING_NAME_PREFIXES.any { name.startsWith(it) }
    }

    private fun matchesFolder(relativePath: String?, bucketName: String?, folders: Set<String>): Boolean {
        if (bucketName != null && normalize(bucketName) in folders) return true
        return relativePath?.split('/')?.any { it.isNotEmpty() && normalize(it) in folders } == true
    }

    internal fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .filter { it.isLetterOrDigit() }
            .lowercase()

    private val SCREENSHOT_FOLDERS = setOf(
        "screenshots", "screenshot", "capturasdetela", "capturasdeecra", "capturadetela", "capturasdepantalla",
    )

    private val RECORDING_FOLDERS = setOf(
        "screenrecorder", "screenrecordings", "screenrecording", "screenrecords", "screenrecord",
        "gravacoesdetela", "gravacoesdeecra", "gravacaodetela", "grabacionesdepantalla",
    )

    private val RECORDING_NAME_PREFIXES = listOf("screenrecording", "screenrecord", "screenrecorder")
}
