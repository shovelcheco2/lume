package io.github.shovelcheco2.lume.feature.show.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.InsetGroup
import io.github.shovelcheco2.lume.core.designsystem.components.LumeListRow
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSlider
import io.github.shovelcheco2.lume.core.designsystem.components.LumeToggleRow
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.feature.show.R
import io.github.shovelcheco2.lume.feature.show.audio.rememberMusicPicker
import io.github.shovelcheco2.lume.feature.show.engine.BuiltInTrack
import io.github.shovelcheco2.lume.feature.show.engine.MusicSource
import io.github.shovelcheco2.lume.feature.show.engine.ShowSettings
import io.github.shovelcheco2.lume.feature.show.engine.ShowTheme
import io.github.shovelcheco2.lume.feature.show.engine.VideoMode
import kotlin.math.roundToInt

private const val MIN_PHOTO = 2f
private const val MAX_PHOTO = 10f
private const val MIN_VIDEO_LIMIT = 5f
private const val MAX_VIDEO_LIMIT = 30f

@Composable
internal fun ShowOptionsSheet(
    visible: Boolean,
    settings: ShowSettings,
    onSettingsChange: (ShowSettings) -> Unit,
    onDismiss: () -> Unit,
    animatePreviews: Boolean = true,
) {
    LumeSheet(visible = visible, onDismissRequest = onDismiss) {
        ShowOptionsContent(settings, onSettingsChange, onDismiss, animatePreviews)
    }
}

@Composable
internal fun ColumnScope.ShowOptionsContent(
    settings: ShowSettings,
    onSettingsChange: (ShowSettings) -> Unit,
    onDone: () -> Unit,
    animatePreviews: Boolean = true,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val current by rememberUpdatedState(settings)
    val change by rememberUpdatedState(onSettingsChange)
    val pickMusic = rememberMusicPicker { change(current.copy(musicSource = it)) }

    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(44.dp)) {
        BasicText(
            stringResource(R.string.show_ui_options),
            style = type.headline.copy(color = colors.label, textAlign = TextAlign.Center),
            modifier = Modifier.align(Alignment.Center).semantics { heading() },
        )
        BasicText(
            stringResource(R.string.show_ui_done),
            style = type.body.copy(color = colors.tint, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedRectangle(8.dp))
                .clickable(role = Role.Button, onClick = onDone)
                .padding(horizontal = 6.dp, vertical = 8.dp),
        )
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        BasicText(
            stringResource(R.string.show_ui_theme).uppercase(),
            style = type.footnote.copy(color = colors.secondaryLabel),
            modifier = Modifier.padding(start = 32.dp, top = 10.dp, bottom = 7.dp).semantics { heading() },
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) {
            items(ShowTheme.entries, key = { it.name }) { theme ->
                ThemeCard(
                    theme = theme,
                    selected = theme == settings.theme,
                    animate = animatePreviews,
                    onClick = { change(current.copy(theme = theme)) },
                )
            }
        }

        InsetGroup(header = stringResource(R.string.show_ui_music)) {
            CheckRow(stringResource(R.string.show_music_none), settings.musicSource == MusicSource.None) {
                change(current.copy(musicSource = MusicSource.None))
            }
            for (track in BuiltInTrack.entries) {
                val source = MusicSource.BuiltIn(track)
                CheckRow(stringResource(track.label()), settings.musicSource == source) {
                    change(current.copy(musicSource = source))
                }
            }
            val device = settings.musicSource as? MusicSource.Device
            LumeListRow(
                title = stringResource(R.string.show_music_from_device),
                subtitle = device?.title,
                icon = LumeIcons.MusicNote,
                showChevron = device == null,
                onClick = pickMusic,
                trailing = if (device != null) ({ Check() }) else null,
            )
        }

        InsetGroup(
            header = stringResource(R.string.show_ui_photo_time),
            footer = if (settings.theme == ShowTheme.Origami || settings.theme == ShowTheme.Magazine) {
                stringResource(R.string.show_ui_photo_time_origami)
            } else {
                null
            },
        ) {
            val seconds = settings.photoSeconds.coerceIn(MIN_PHOTO, MAX_PHOTO)
            SliderRow(
                value = seconds,
                range = MIN_PHOTO..MAX_PHOTO,
                steps = (MAX_PHOTO - MIN_PHOTO).toInt() - 1,
                label = stringResource(R.string.show_ui_seconds, seconds.roundToInt().toString()),
                onChange = { v ->
                    val s = v.roundToInt().toFloat()
                    if (s != current.photoSeconds) change(current.copy(photoSeconds = s))
                },
            )
        }

        InsetGroup(header = stringResource(R.string.show_ui_videos), footer = stringResource(R.string.show_ui_videos_footer)) {
            val limit = settings.videoLimitSeconds.toString()
            CheckRow(stringResource(R.string.show_ui_videos_full), settings.videoMode == VideoMode.Full) {
                change(current.copy(videoMode = VideoMode.Full))
            }
            CheckRow(stringResource(R.string.show_ui_videos_limit, limit), settings.videoMode == VideoMode.LimitSeconds) {
                change(current.copy(videoMode = VideoMode.LimitSeconds))
            }
            CheckRow(stringResource(R.string.show_ui_videos_clip, limit), settings.videoMode == VideoMode.Clip) {
                change(current.copy(videoMode = VideoMode.Clip))
            }
            if (settings.videoMode != VideoMode.Full) {
                val v = settings.videoLimitSeconds.toFloat().coerceIn(MIN_VIDEO_LIMIT, MAX_VIDEO_LIMIT)
                SliderRow(
                    value = v,
                    range = MIN_VIDEO_LIMIT..MAX_VIDEO_LIMIT,
                    steps = ((MAX_VIDEO_LIMIT - MIN_VIDEO_LIMIT) / 5f).toInt() - 1,
                    label = stringResource(R.string.show_ui_seconds, v.roundToInt().toString()),
                    title = stringResource(R.string.show_ui_videos_length),
                    onChange = { x ->
                        val s = x.roundToInt()
                        if (s != current.videoLimitSeconds) change(current.copy(videoLimitSeconds = s))
                    },
                )
            }
        }

        InsetGroup {
            LumeToggleRow(stringResource(R.string.show_ui_video_sound), settings.playVideoSound, { change(current.copy(playVideoSound = it)) })
            LumeToggleRow(stringResource(R.string.show_ui_loop), settings.loop, { change(current.copy(loop = it)) })
            LumeToggleRow(stringResource(R.string.show_ui_shuffle), settings.shuffle, { change(current.copy(shuffle = it)) })
        }
    }
}

@StringRes
private fun BuiltInTrack.label(): Int = when (this) {
    BuiltInTrack.MusicBox -> R.string.show_track_music_box
    BuiltInTrack.Beach -> R.string.show_track_beach
    BuiltInTrack.Softly -> R.string.show_track_softly
}

@StringRes
internal fun ShowTheme.label(): Int = when (this) {
    ShowTheme.Classic -> R.string.show_ui_theme_classic
    ShowTheme.KenBurns -> R.string.show_ui_theme_ken_burns
    ShowTheme.Dissolve -> R.string.show_ui_theme_dissolve
    ShowTheme.Push -> R.string.show_ui_theme_push
    ShowTheme.Reflections -> R.string.show_ui_theme_reflections
    ShowTheme.Origami -> R.string.show_ui_theme_origami
    ShowTheme.Magazine -> R.string.show_ui_theme_magazine
}

@Composable
private fun Check() {
    LumeIcon(LumeIcons.Checkmark, null, tint = LumeTheme.colors.tint, size = 18.dp)
}

@Composable
private fun CheckRow(title: String, checked: Boolean, onClick: () -> Unit) {
    LumeListRow(
        title = title,
        modifier = Modifier.semantics { selected = checked },
        onClick = onClick,
        trailing = if (checked) ({ Check() }) else ({ Box(Modifier.size(18.dp)) }),
    )
}

@Composable
private fun SliderRow(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    label: String,
    onChange: (Float) -> Unit,
    title: String? = null,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Column(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (title != null) {
            BasicText(title, style = type.body.copy(color = colors.label), modifier = Modifier.padding(bottom = 2.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            LumeIcon(LumeIcons.Clock, null, tint = colors.secondaryLabel, size = 18.dp)
            LumeSlider(
                value = value,
                onValueChange = onChange,
                valueRange = range,
                steps = steps,
                stateDescription = label,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            BasicText(
                label,
                style = type.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.End),
                maxLines = 1,
                modifier = Modifier.size(width = 44.dp, height = 22.dp),
            )
        }
    }
}

private val CardWidth = 86.dp
private val CardHeight = 124.dp

@Composable
private fun ThemeCard(theme: ShowTheme, selected: Boolean, animate: Boolean, onClick: () -> Unit) {
    val colors = LumeTheme.colors
    val name = stringResource(theme.label())
    Column(
        Modifier
            .clip(RoundedRectangle(16.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = name
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = RoundedRectangle(14.dp)
        Box(
            Modifier
                .size(CardWidth + 8.dp, CardHeight + 8.dp)
                .then(if (selected) Modifier.border(2.5.dp, colors.tint, RoundedRectangle(18.dp)) else Modifier)
                .padding(4.dp),
        ) {
            ThemePreview(theme, Modifier.size(CardWidth, CardHeight).clip(shape), animate = animate && selected)
        }
        BasicText(
            name,
            style = type(selected),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun type(selected: Boolean) = LumeTheme.typography.footnote.copy(
    color = if (selected) LumeTheme.colors.tint else LumeTheme.colors.label,
    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
)
