package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.SelectionBadge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.PersonCircle
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.people.Person

internal val Person.key: String get() = CollectionRef.PersonRef(id).key

@Composable
fun PersonFace(person: Person) {
    val face = person.face
    if (face != null) {
        AsyncImage(face, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    } else {
        val colors = LumeTheme.colors
        Box(Modifier.fillMaxSize().background(colors.secondaryFill), contentAlignment = Alignment.Center) {
            LumeIcon(LumeIcons.PersonFill, null, tint = colors.secondaryLabel, size = 34.dp)
        }
    }
}

@Composable
internal fun personMenu(person: Person, meTaken: Boolean, pinned: Boolean, callbacks: CollectionsCallbacks, onAlert: (AlbumAlert) -> Unit): List<LumeMenuSection> {
    val unnamed = stringResource(R.string.person_remove_unnamed)
    return listOf(
        LumeMenuSection(
            listOfNotNull(
                LumeMenuItem(
                    stringResource(if (person.name == null) R.string.person_add_name else R.string.person_rename),
                    trailingIcon = LumeIcons.Pencil,
                ) { onAlert(AlbumAlert.NamePerson(person.id, person.name.orEmpty())) },
                LumeMenuItem(
                    stringResource(if (person.isFavorite) R.string.person_unfavorite else R.string.person_favorite),
                    trailingIcon = if (person.isFavorite) LumeIcons.HeartFill else LumeIcons.Heart,
                ) { callbacks.setPersonFavorite(person.id, !person.isFavorite) },
                LumeMenuItem(
                    stringResource(if (pinned) R.string.album_unpin else R.string.album_pin),
                    trailingIcon = LumeIcons.Star,
                ) { callbacks.setPinned(person.key, !pinned) },
                if (person.isMe) {
                    LumeMenuItem(stringResource(R.string.person_not_me), trailingIcon = LumeIcons.Person) { callbacks.setPersonMe(person.id, false) }
                } else if (!meTaken && !person.isPet) {
                    LumeMenuItem(stringResource(R.string.person_this_is_me), trailingIcon = LumeIcons.Person) { callbacks.setPersonMe(person.id, true) }
                } else {
                    null
                },
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.person_remove_menu), trailingIcon = LumeIcons.PersonFill, destructive = true) {
                    onAlert(AlbumAlert.RemovePerson(person.id, person.name ?: unnamed))
                },
            ),
        ),
    )
}

@Composable
private fun PersonItem(
    person: Person,
    size: Dp,
    meTaken: Boolean,
    pinned: Boolean,
    callbacks: CollectionsCallbacks,
    onAlert: (AlbumAlert) -> Unit,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
    showMe: Boolean = false,
    selecting: Boolean = false,
    selected: Boolean = false,
    onToggle: () -> Unit = {},
) {
    val circle: @Composable (Modifier) -> Unit = { m ->
        Box(m) {
            PersonCircle(
                name = person.name,
                size = size,
                isFavorite = person.isFavorite,
                caption = if (showMe && person.isMe) stringResource(R.string.person_me_caption) else null,
            ) { PersonFace(person) }
            if (selecting) {
                val badge = Modifier.align(Alignment.TopStart).offset(x = size - 28.dp, y = size - 28.dp)
                if (selected) {
                    SelectionBadge(LumeTheme.colors.tint, badge)
                } else {
                    Box(badge.size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.2f)).border(1.5.dp, Color.White, CircleShape))
                }
            }
        }
    }
    if (selecting) {
        val label = person.name ?: stringResource(R.string.person_remove_unnamed)
        circle(
            modifier
                .selectable(selected = selected, onClick = onToggle, role = Role.Checkbox)
                .semantics { contentDescription = label },
        )
    } else {
        ContextMenuBox(sections = personMenu(person, meTaken, pinned, callbacks, onAlert), onClick = { open(person.key) }, modifier = modifier) {
            circle(Modifier)
        }
    }
}

@Composable
internal fun PeopleRow(
    people: List<Person>,
    pinnedPeople: Set<Long>,
    pending: Int,
    size: Dp,
    sideMargin: Dp,
    gap: Dp,
    callbacks: CollectionsCallbacks,
    onAlert: (AlbumAlert) -> Unit,
    open: (String) -> Unit,
    empty: @Composable () -> Unit,
) {
    if (people.isEmpty()) {
        empty()
        return
    }
    val meTaken = people.any { it.isMe }
    LazyRow(contentPadding = PaddingValues(horizontal = sideMargin), horizontalArrangement = Arrangement.spacedBy(gap)) {
        items(people, key = { it.id }) { person -> PersonItem(person, size, meTaken, person.id in pinnedPeople, callbacks, onAlert, open) }
    }
}

@Composable
internal fun peopleEmptyBody(pending: Int): String =
    if (pending > 0) {
        pluralStringResource(R.plurals.people_analyzing, pending, LocalFormats.number(pending))
    } else {
        stringResource(R.string.people_empty_body)
    }

@Composable
internal fun PeopleGridScreen(
    title: String,
    people: List<Person>,
    pinnedPeople: Set<Long>,
    pending: Int,
    callbacks: CollectionsCallbacks,
    onAlert: (AlbumAlert) -> Unit,
    onBack: () -> Unit,
    open: (String) -> Unit,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val colors = LumeTheme.colors
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(stateSaver = listSaver<List<Long>, Long>(save = { it }, restore = { it })) { mutableStateOf(emptyList<Long>()) }
    var confirmMerge by rememberSaveable { mutableStateOf(false) }
    val chosen = selected.filter { id -> people.any { it.id == id } }
    val mergeable = chosen.size >= 2 && people.filter { it.id in chosen }.map { it.isPet }.distinct().size == 1
    fun endSelection() {
        selecting = false
        selected = emptyList()
    }
    GlassBackdropHost(
        content = { m ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = gridState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = status + TitleRowHeight, bottom = nav + 32.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = m.fillMaxSize().background(colors.background),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "title") {
                    BasicText(
                        title,
                        style = LumeTheme.typography.largeTitle.copy(color = colors.label),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp).semantics { heading() },
                    )
                }
                if (people.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                        BasicText(
                            peopleEmptyBody(pending),
                            style = LumeTheme.typography.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                            modifier = Modifier.fillMaxWidth().padding(top = 80.dp, start = 20.dp, end = 20.dp),
                        )
                    }
                }
                val meTaken = people.any { it.isMe }
                items(people, key = { it.id }) { person ->
                    Box(contentAlignment = Alignment.TopCenter) {
                        PersonItem(
                            person, 104.dp, meTaken, person.id in pinnedPeople, callbacks, onAlert, open, showMe = true,
                            selecting = selecting,
                            selected = person.id in chosen,
                            onToggle = { selected = if (person.id in selected) selected - person.id else selected + person.id },
                        )
                    }
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                PushedTopBar(title, scrolledPx = {
                    if (gridState.firstVisibleItemIndex > 0) Float.MAX_VALUE else gridState.firstVisibleItemScrollOffset.toFloat()
                }, onBack = onBack, actions = {
                    if (selecting) {
                        GlassCapsuleButton(stringResource(R.string.album_cancel), ::endSelection)
                    } else if (people.isNotEmpty()) {
                        GlassCapsuleButton(stringResource(R.string.detail_select), { selecting = true })
                    }
                })
                if (selecting) {
                    GlassCapsuleButton(
                        stringResource(R.string.people_merge),
                        { confirmMerge = true },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = nav + 12.dp),
                        tinted = true,
                        enabled = mergeable,
                    )
                }
            }
        },
    )
    LumeAlert(
        visible = confirmMerge,
        title = stringResource(R.string.people_merge_title),
        message = stringResource(R.string.people_merge_message),
        actions = listOf(
            LumeAlertAction(stringResource(R.string.album_cancel), onClick = { confirmMerge = false }),
            LumeAlertAction(stringResource(R.string.people_merge_action), primary = true) {
                callbacks.mergePeople(chosen)
                confirmMerge = false
                endSelection()
            },
        ),
        onDismissRequest = { confirmMerge = false },
    )
}
