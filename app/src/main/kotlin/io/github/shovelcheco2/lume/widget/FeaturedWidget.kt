package io.github.shovelcheco2.lume.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.shovelcheco2.lume.MainActivity
import io.github.shovelcheco2.lume.R
import io.github.shovelcheco2.lume.core.designsystem.DarkLumeColors
import io.github.shovelcheco2.lume.core.designsystem.LightLumeColors
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.launch.LaunchLinks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.DateFormat
import java.util.Date

@EntryPoint
@InstallIn(SingletonComponent::class)
interface FeaturedWidgetEntryPoint {
    fun media(): MediaRepository
    fun memories(): MemoriesRepository
    fun collections(): CollectionsRepository
}

private class FeaturedContent(val candidate: FeaturedCandidate?, val bitmap: Bitmap?)

class FeaturedWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val content = load(context)
        provideContent { WidgetContent(content) }
    }

    private suspend fun load(context: Context): FeaturedContent = withContext(Dispatchers.IO) {
        val deps = EntryPointAccessors.fromApplication(context, FeaturedWidgetEntryPoint::class.java)
        val candidates = runCatching { candidates(context, deps) }.getOrDefault(emptyList())
        val pick = FeaturedRotation.pick(candidates, System.currentTimeMillis())
        val item = pick?.let { deps.media().get(it.mediaId) }?.takeIf(::isVisible)
        val bitmap = item?.let { runCatching { context.contentResolver.loadThumbnail(it.uri, Size(THUMB_PX, THUMB_PX), null) }.getOrNull() }
        FeaturedContent(pick, bitmap)
    }

    private suspend fun candidates(context: Context, deps: FeaturedWidgetEntryPoint): List<FeaturedCandidate> {
        // The flows come from Room and emit at once; the timeout only guards a widget update against a stuck query.
        val memories = withTimeoutOrNull(5_000) { deps.memories().memories().first() }.orEmpty()
            .filter { it.coverId != null }
            .take(MEMORY_LIMIT)
        val featured = withTimeoutOrNull(5_000) { deps.collections().featured(FEATURED_LIMIT).first() }.orEmpty()
        val ids = memories.mapNotNull { it.coverId } + featured.map { it.id }
        val visible = deps.media().getAll(ids).filter(::isVisible).associateBy { it.id }
        val dates = DateFormat.getDateInstance(DateFormat.MEDIUM)
        return FeaturedRotation.merge(
            memories = memories.mapNotNull { m ->
                val cover = m.coverId?.let(visible::get) ?: return@mapNotNull null
                FeaturedCandidate(cover.id, m.id, m.title, m.subtitle)
            },
            featured = featured.mapNotNull { f ->
                val item = visible[f.id] ?: return@mapNotNull null
                val date = dates.format(Date(item.dateTaken))
                val city = item.place?.city
                FeaturedCandidate(item.id, null, city ?: context.getString(R.string.widget_featured_title), date)
            },
        )
    }

    private fun isVisible(item: MediaItem) = !item.isHidden && !item.isInVault && !item.isTrashed

    @Composable
    private fun WidgetContent(content: FeaturedContent) {
        val candidate = content.candidate
        val bitmap = content.bitmap
        val context = androidx.glance.LocalContext.current
        val link = when {
            candidate?.memoryId != null -> LaunchLinks.memory(candidate.memoryId)
            candidate != null -> LaunchLinks.media(candidate.mediaId)
            else -> null
        }
        val open = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .also { intent -> link?.let { intent.data = it.toUri() } }
        val base = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(android.R.dimen.system_app_widget_background_radius)
            .clickable(actionStartActivity(open))
        if (bitmap == null || candidate == null) {
            Box(
                base.background(ColorProvider(day = LightLumeColors.secondaryBackground, night = DarkLumeColors.secondaryBackground)).padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    context.getString(R.string.widget_featured_empty),
                    style = TextStyle(
                        color = ColorProvider(day = LightLumeColors.secondaryLabel, night = DarkLumeColors.secondaryLabel),
                        fontSize = 13.sp,
                    ),
                )
            }
            return
        }
        val small = LocalSize.current.width < MEDIUM.width
        Box(base, contentAlignment = Alignment.BottomStart) {
            Image(
                ImageProvider(bitmap),
                contentDescription = candidate.title,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize(),
            )
            Box(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_scrim))) {}
            Column(GlanceModifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                val white = ColorProvider(day = Color.White, night = Color.White)
                candidate.title?.let {
                    Text(
                        it,
                        maxLines = 2,
                        style = TextStyle(color = white, fontSize = if (small) 15.sp else 19.sp, fontWeight = FontWeight.Bold),
                    )
                }
                candidate.subtitle?.let {
                    Text(
                        it.uppercase(),
                        maxLines = 1,
                        style = TextStyle(color = white, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    )
                }
            }
        }
    }

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val MEDIUM = DpSize(250.dp, 110.dp)
        private val LARGE = DpSize(250.dp, 250.dp)
        private const val THUMB_PX = 720
        private const val MEMORY_LIMIT = 8
        private const val FEATURED_LIMIT = 16

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        fun refresh(context: Context) {
            scope.launch { runCatching { FeaturedWidget().updateAll(context) } }
        }
    }
}

class FeaturedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FeaturedWidget()
}
