package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.emptyBackdrop
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.components.InsetGroup
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeListRow
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.LumeToggleRow
import io.github.shovelcheco2.lume.core.designsystem.components.SheetDetent
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.settings.LumeSettings

@Composable
internal fun ProfileSheet(
    visible: Boolean,
    profile: ProfileUi,
    callbacks: CollectionsCallbacks,
    onDismiss: () -> Unit,
    onResetMemories: () -> Unit = {},
) {
    var confirmReset by remember { mutableStateOf(false) }
    var confirmResetPeople by remember { mutableStateOf(false) }
    LumeSheet(visible = visible, onDismissRequest = onDismiss, detents = listOf(SheetDetent.Large)) {
        ProfileContent(profile, callbacks, onClose = onDismiss, onResetMemories = { confirmReset = true }, onResetPeople = { confirmResetPeople = true })
    }
    LumeAlert(
        visible = confirmReset,
        title = stringResource(R.string.profile_reset_memories_title),
        message = stringResource(R.string.profile_reset_memories_body),
        onDismissRequest = { confirmReset = false },
        actions = listOf(
            LumeAlertAction(stringResource(R.string.profile_reset_cancel)) { confirmReset = false },
            LumeAlertAction(stringResource(R.string.profile_reset), destructive = true) {
                confirmReset = false
                onResetMemories()
            },
        ),
    )
    LumeAlert(
        visible = confirmResetPeople,
        title = stringResource(R.string.profile_reset_people_title),
        message = stringResource(R.string.profile_reset_people_body),
        onDismissRequest = { confirmResetPeople = false },
        actions = listOf(
            LumeAlertAction(stringResource(R.string.profile_reset_cancel)) { confirmResetPeople = false },
            LumeAlertAction(stringResource(R.string.profile_reset), destructive = true) {
                confirmResetPeople = false
                callbacks.resetPeople()
            },
        ),
    )
}

@Composable
internal fun ProfileContent(
    profile: ProfileUi,
    callbacks: CollectionsCallbacks,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onResetMemories: () -> Unit = {},
    onResetPeople: () -> Unit = {},
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 44.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AccountAvatar(profile.name, size = 88.dp)
            Spacer(Modifier.height(18.dp))
            NameField(profile.name, callbacks::setProfileName)
            Spacer(Modifier.height(18.dp))
            BasicText(
                stringResource(
                    R.string.profile_counts,
                    pluralStringResource(R.plurals.profile_photos, profile.photos, LocalFormats.number(profile.photos)),
                    pluralStringResource(R.plurals.profile_videos, profile.videos, LocalFormats.number(profile.videos)),
                ),
                style = type.subheadline.copy(color = colors.label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(2.dp))
            BasicText(
                stringResource(R.string.profile_storage),
                style = type.footnote.copy(color = colors.label, textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(16.dp))
            InsetGroup(
                header = stringResource(R.string.profile_viewing),
                footer = stringResource(R.string.profile_full_hdr_footer),
                prominentHeader = true,
            ) {
                LumeToggleRow(stringResource(R.string.profile_autoplay_motion), profile.autoPlayMotion, callbacks::setAutoPlayMotion)
                LumeToggleRow(stringResource(R.string.profile_loop_videos), profile.loopVideos, callbacks::setLoopVideos)
                LumeToggleRow(stringResource(R.string.profile_full_hdr), profile.fullHdr, callbacks::setFullHdr)
            }
            InsetGroup(
                header = stringResource(R.string.profile_library),
                footer = stringResource(R.string.profile_hide_whatsapp_footer),
                prominentHeader = true,
            ) {
                LumeToggleRow(stringResource(R.string.profile_hide_whatsapp), profile.hideWhatsApp, callbacks::setHideWhatsApp)
            }
            InsetGroup(
                header = stringResource(R.string.profile_highlights),
                footer = stringResource(R.string.profile_show_featured_footer),
                prominentHeader = true,
            ) {
                LumeToggleRow(stringResource(R.string.profile_show_featured), profile.showFeatured, callbacks::setShowFeatured)
            }
            InsetGroup(footer = stringResource(R.string.profile_show_holidays_footer)) {
                LumeToggleRow(stringResource(R.string.profile_show_holidays), profile.showHolidays, callbacks::setShowHolidays)
            }
            InsetGroup(footer = stringResource(R.string.profile_reset_memories_footer)) {
                LumeListRow(stringResource(R.string.profile_reset_memories), tinted = true, onClick = onResetMemories)
            }
            InsetGroup(footer = stringResource(R.string.profile_reset_people_footer)) {
                LumeListRow(stringResource(R.string.profile_reset_people), tinted = true, onClick = onResetPeople)
            }
        }
        // Over a flat panel the glass has nothing to refract; its frosted fallback is what iOS shows there.
        GlassCircleButton(
            LumeIcons.Close,
            stringResource(R.string.profile_close),
            onClose,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 16.dp),
            backdrop = emptyBackdrop(),
        )
    }
}

/**
 * The name under the avatar, edited in place: a tap puts the cursor in it. Typed text stays local so a trailing
 * space survives while the stored name is trimmed.
 */
@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val focus = LocalFocusManager.current
    var text by rememberSaveable { mutableStateOf(name) }
    val label = stringResource(R.string.profile_name_edit)
    val style = type.title1.copy(color = colors.label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    BasicTextField(
        value = text,
        onValueChange = {
            text = it
            onChange(it)
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(colors.tint),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (text.isEmpty()) {
                    BasicText(stringResource(R.string.profile_name_placeholder), style = style.copy(color = colors.tertiaryLabel))
                }
                inner()
            }
        },
    )
}

@Composable
internal fun AccountAvatar(name: String, size: Dp, modifier: Modifier = Modifier) {
    val colors = LumeTheme.colors
    val initials = LumeSettings.initials(name)
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(colors.gray, colors.gray2))),
        contentAlignment = Alignment.Center,
    ) {
        if (initials.isEmpty()) {
            LumeIcon(
                LumeIcons.PersonFill,
                null,
                tint = colors.background,
                size = size * 0.6f,
                modifier = Modifier.padding(top = size * 0.14f),
            )
        } else {
            BasicText(
                initials,
                style = LumeTheme.typography.largeTitle.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    fontSize = (size.value * 0.42f).sp,
                ),
                maxLines = 1,
            )
        }
    }
}
