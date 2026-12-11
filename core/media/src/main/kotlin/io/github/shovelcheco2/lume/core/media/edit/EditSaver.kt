package io.github.shovelcheco2.lume.core.media.edit

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.actions.DuplicateNaming
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface EditWrite {
    data object Done : EditWrite

    class NeedsAccess(val sender: IntentSender) : EditWrite

    data object Failed : EditWrite
}

data class EditSource(
    val model: Any,
    val width: Int,
    val height: Int,
    val fromOriginal: Boolean,
    val motion: MotionSource? = null,
)

interface EditSaver {
    fun hasOriginal(mediaId: Long): Boolean

    suspend fun source(item: MediaItem): EditSource

    suspend fun save(item: MediaItem, recipe: EditRecipe): EditWrite

    suspend fun saveCopy(item: MediaItem, recipe: EditRecipe): Long?

    suspend fun revert(item: MediaItem): EditWrite

    val progress: StateFlow<Float?>
}

@Singleton
class MediaStoreEditSaver @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val edits: EditRepository,
    private val sync: MediaSync,
) : EditSaver {
    private val resolver get() = context.contentResolver
    private val backups = OriginalBackups(File(context.filesDir, "originals"))
    private val lock = Mutex()
    private val exportProgress = MutableStateFlow<Float?>(null)
    override val progress: StateFlow<Float?> get() = exportProgress

    override fun hasOriginal(mediaId: Long): Boolean = backups.has(mediaId)

    override suspend fun source(item: MediaItem): EditSource = withContext(Dispatchers.IO) {
        val motion = motionOf(item)
        if (!backups.has(item.id)) {
            return@withContext EditSource(item.uri, item.displayWidth, item.displayHeight, false, motion)
        }
        val file = backups.file(item.id)
        val size = if (item.isVideo) VideoExporter.uprightSize(file) else EditExporter.uprightSize(file)
        val (w, h) = size ?: (item.displayWidth to item.displayHeight)
        EditSource(file, w, h, true, motion)
    }

    private fun motionOf(item: MediaItem): MotionSource? {
        if (item.isVideo) return null
        item.livePhotoVideo?.let { return MotionSource(it, null, -1L) }
        if (backups.has(item.id)) return MotionClip.embeddedIn(backups.file(item.id))
        return item.motionPhoto?.let { MotionSource(item.uri, it.videoOffsetFromEnd, it.presentationTimestampUs) }
    }

    override suspend fun save(item: MediaItem, recipe: EditRecipe): EditWrite = lock.withLock {
        withContext(Dispatchers.IO) { saveLocked(item, recipe) }
    }

    override suspend fun revert(item: MediaItem): EditWrite = lock.withLock {
        withContext(Dispatchers.IO) {
            if (!backups.has(item.id)) {
                edits.revert(item.id)
                return@withContext EditWrite.Done
            }
            if (!canWrite(item.uri)) return@withContext accessRequest(item)
            if (!restore(item)) return@withContext EditWrite.Failed
            edits.revert(item.id)
            backups.remove(item.id)
            sync.requestSync()
            EditWrite.Done
        }
    }

    private suspend fun saveLocked(item: MediaItem, recipe: EditRecipe): EditWrite {
        if (item.isInVault) {
            edits.save(item.id, recipe, item.dateModified)
            return EditWrite.Done
        }
        val kept = backups.has(item.id)
        val motion = motionOf(item)
        if (!bakes(item, recipe, motion)) {
            if (!kept) {
                edits.save(item.id, recipe, item.dateModified)
                return EditWrite.Done
            }
            if (!canWrite(item.uri)) return accessRequest(item)
            if (!restore(item)) return EditWrite.Failed
            backups.remove(item.id)
            edits.save(item.id, recipe, modifiedOf(item.uri) ?: item.dateModified)
            sync.requestSync()
            return EditWrite.Done
        }
        if (!canWrite(item.uri)) return accessRequest(item)

        val created = runCatching {
            backups.keep(item.id, OriginalInfo(item.displayName, item.mimeType, item.dateTaken)) { out ->
                openOriginal(item.uri).use { it.copyTo(out) }
            }
        }.getOrElse { return EditWrite.Failed }
        val info = backups.info(item.id) ?: return EditWrite.Failed
        val output = EditOutput.of(info.mimeType)
        val rendered = File(context.cacheDir, "edit-${item.id}.render")
        try {
            if (item.isVideo) {
                exportVideo(backups.file(item.id), recipe, info.dateTaken, rendered)
            } else {
                render(item.id, backups.file(item.id), motion, recipe, output, rendered)
            }
        } catch (e: Throwable) {
            rendered.delete()
            if (created) backups.remove(item.id)
            if (e is Error && e !is OutOfMemoryError) throw e
            return EditWrite.Failed
        }
        val written = write(rendered, item.uri)
        rendered.delete()
        if (!written) {
            // The file may be truncated: put the original back before giving up.
            restore(item)
            if (created) backups.remove(item.id)
            return EditWrite.Failed
        }
        val (name, mime) = outputOf(item, info, output)
        update(item.uri, name, mime, info.dateTaken, item.displayName)
        edits.save(item.id, recipe, modifiedOf(item.uri) ?: item.dateModified)
        sync.requestSync()
        return EditWrite.Done
    }

    override suspend fun saveCopy(item: MediaItem, recipe: EditRecipe): Long? = withContext(Dispatchers.IO) {
        // A copy in MediaStore would make a vault photo public again.
        if (item.isInVault) return@withContext null
        val info = backups.info(item.id) ?: OriginalInfo(item.displayName, item.mimeType, item.dateTaken)
        val staged = if (backups.has(item.id)) null else File(context.cacheDir, "edit-${item.id}.source")
        val rendered = File(context.cacheDir, "edit-${item.id}.copy")
        val id = try {
            val source = staged?.also { f -> openOriginal(item.uri).use { input -> f.outputStream().use(input::copyTo) } }
                ?: backups.file(item.id)
            val output = EditOutput.of(info.mimeType)
            if (item.isVideo) {
                exportVideo(source, recipe, info.dateTaken, rendered)
            } else {
                render(item.id, source, motionOf(item), recipe, output, rendered)
            }
            val (renamed, mime) = outputOf(item, info, output)
            val folder = DuplicateNaming.folder(item.relativePath, isVideo = item.isVideo)
            val name = DuplicateNaming.nextNames(listOf(renamed), namesIn(folder)).first()
            insert(rendered, name, mime, folder, info.dateTaken, item.volume, item.isVideo)
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        } finally {
            staged?.delete()
            rendered.delete()
        }
        if (id != null) sync.requestSync()
        id
    }

    /**
     * Whether the file has to be written: color, geometry or a new key photo change the still; for a Motion Photo the
     * clip lives in the same file, so a trim, mute or LIVE off rewrites it too. An iPhone pair's MOV is left alone
     * and those choices only live in the recipe, which the viewer honors while playing.
     */
    private fun bakes(item: MediaItem, recipe: EditRecipe, motion: MotionSource?): Boolean {
        if (item.isVideo) return !recipe.isIdentity
        val m = recipe.motion
        if (recipe.hasAdjustments || recipe.hasFilter || !recipe.crop.isIdentity || recipe.hasMarkup) return true
        if (motion == null) return false
        if (m.keyFrameUs != null) return true
        return motion.offsetFromEnd != null && (m.liveOff || m.muted || m.trimStartUs != null || m.trimEndUs != null)
    }

    private suspend fun render(id: Long, source: File, motion: MotionSource?, recipe: EditRecipe, output: EditOutput, target: File) {
        val temps = mutableListOf<File>()
        try {
            val m = recipe.motion
            var extracted: File? = null
            fun clip(): File = extracted ?: File(context.cacheDir, "edit-$id.clip").also { f ->
                temps += f
                MotionClip.extract(context, checkNotNull(motion), f)
                extracted = f
            }
            val still = m.keyFrameUs?.takeIf { motion != null }?.let { t ->
                checkNotNull(MotionClip.frame(clip(), t)) { "no frame at $t" }
            }
            val out = when {
                // Markup only goes on the still, so the clip would no longer match it: iOS turns the Live Photo off.
                motion?.offsetFromEnd == null || m.liveOff || recipe.hasMarkup -> MotionOut.None
                m.keyFrameUs == null && !m.muted && m.trimStartUs == null && m.trimEndUs == null && carriesAsIs(source) ->
                    MotionOut.Carry
                else -> {
                    val start = m.trimStartUs ?: 0L
                    val video = if (m.muted || m.trimStartUs != null || m.trimEndUs != null) {
                        File(context.cacheDir, "edit-$id.cut.mp4").also { f ->
                            temps += f
                            MotionClip.transform(context, clip(), start, m.trimEndUs, m.muted, f)
                        }
                    } else {
                        clip()
                    }
                    MotionOut.Embed(video, MotionTimeline.presentationAfterTrim(m.keyFrameUs ?: motion.stillUs, start))
                }
            }
            EditExporter.render(source, recipe, output, out, target, still)
        } finally {
            temps.forEach(File::delete)
        }
    }

    private suspend fun exportVideo(source: File, recipe: EditRecipe, dateTaken: Long, target: File) {
        exportProgress.value = 0f
        try {
            VideoExporter.export(context, source, recipe, dateTaken, target) { exportProgress.value = it }
        } finally {
            exportProgress.value = null
        }
    }

    private fun outputOf(item: MediaItem, info: OriginalInfo, output: EditOutput): Pair<String, String> =
        if (item.isVideo) {
            VideoTimeline.outputName(info.displayName) to VideoTimeline.OUTPUT_MIME
        } else {
            output.rename(info.displayName) to output.mimeType
        }

    private fun carriesAsIs(source: File): Boolean {
        val bytes = source.readBytes()
        return JpegSplice.primaryEnd(bytes) > 0 && JpegSplice.xmpSegment(bytes) != null
    }

    private fun canWrite(uri: Uri): Boolean =
        context.checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_WRITE_URI_PERMISSION) ==
            PackageManager.PERMISSION_GRANTED

    private fun accessRequest(item: MediaItem): EditWrite = runCatching {
        EditWrite.NeedsAccess(MediaStore.createWriteRequest(resolver, listOf(item.uri)).intentSender)
    }.getOrDefault(EditWrite.Failed)

    private fun openOriginal(uri: Uri): InputStream {
        val located = context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (located) {
            runCatching { resolver.openInputStream(MediaStore.setRequireOriginal(uri)) }.getOrNull()?.let { return it }
        }
        return checkNotNull(resolver.openInputStream(uri)) { "cannot read $uri" }
    }

    private fun write(file: File, uri: Uri): Boolean = runCatching {
        checkNotNull(resolver.openOutputStream(uri, "wt")).use { out -> file.inputStream().use { it.copyTo(out) } }
    }.isSuccess

    private fun restore(item: MediaItem): Boolean {
        val info = backups.info(item.id) ?: return false
        if (!write(backups.file(item.id), item.uri)) return false
        update(item.uri, info.displayName, info.mimeType, info.dateTaken, item.displayName)
        return true
    }

    /**
     * Renames when the format changed (HEIC saved as JPEG and back) and pins the capture date: the rescan after a
     * write reads it from EXIF, and files whose date came from elsewhere would otherwise jump in the timeline.
     */
    private fun update(uri: Uri, displayName: String, mimeType: String, dateTaken: Long, currentName: String) {
        if (!displayName.equals(currentName, ignoreCase = false)) {
            runCatching {
                resolver.update(
                    uri,
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    },
                    null,
                    null,
                )
            }
        }
        runCatching { resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.DATE_TAKEN, dateTaken) }, null, null) }
    }

    private fun modifiedOf(uri: Uri): Long? = runCatching {
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATE_MODIFIED), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull()

    private fun namesIn(folder: String): List<String> = runCatching {
        resolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(folder),
            null,
        )?.use { c -> buildList { while (c.moveToNext()) c.getString(0)?.let(::add) } }
    }.getOrNull().orEmpty()

    private fun insert(file: File, name: String, mimeType: String, folder: String, dateTaken: Long, volume: String, video: Boolean): Long? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.DATE_TAKEN, dateTaken)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (video) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Images.Media.getContentUri(volume)
        val target = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
        if (!write(file, target)) {
            runCatching { resolver.delete(target, null, null) }
            return null
        }
        runCatching { resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) }
        runCatching { resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.DATE_TAKEN, dateTaken) }, null, null) }
        return ContentUris.parseId(target)
    }
}
