/*
 * ************************************************************************
 *  TVAudioPlayer.kt
 * *************************************************************************
 * Copyright © 2026 VLC authors and VideoLAN
 * Author: Nicolas POMEPUY
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston MA 02110-1301, USA.
 * **************************************************************************
 *
 *
 */

package org.videolan.television.ui.compose.composable.screens

import android.graphics.Bitmap
import android.net.Uri
import android.support.v4.media.session.PlaybackStateCompat
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Label
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewmodel.compose.viewModel
import org.videolan.television.ui.compose.composable.components.AudioControlsBottomSheet
import org.videolan.tools.KEY_BLURRED_COVER_BACKGROUND
import org.videolan.tools.KEY_AUDIO_SHOW_BOOKMARK_BUTTONS
import org.videolan.tools.KEY_AUDIO_SHOW_BOOKMARK_MARKERS
import org.videolan.tools.KEY_AUDIO_SHOW_CHAPTER_BUTTONS
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.MediaPlayer
import org.videolan.medialibrary.Tools
import org.videolan.medialibrary.interfaces.media.MediaWrapper
import org.videolan.medialibrary.media.DummyItem
import org.videolan.medialibrary.media.MediaLibraryItem
import org.videolan.medialibrary.stubs.StubMediaWrapper
import org.videolan.medialibrary.stubs.StubPlaylist
import org.videolan.resources.VLCOptions
import org.videolan.television.ui.MediaInfoActivity
import org.videolan.television.ui.TvUtil
import org.videolan.television.ui.compose.composable.components.InvalidationComposable
import org.videolan.television.ui.compose.composable.components.ItemOptionsLine
import org.videolan.television.ui.compose.composable.components.LabeledIconButton
import org.videolan.television.ui.compose.composable.components.MiniVisualizer
import org.videolan.television.ui.compose.composable.components.PlayPause
import org.videolan.television.ui.compose.composable.items.BookmarkItem
import org.videolan.television.ui.compose.theme.BackgroundColorDarkTransparent50
import org.videolan.television.ui.compose.theme.Black
import org.videolan.television.ui.compose.theme.BlackTransparent50
import org.videolan.television.ui.compose.theme.BlackTransparent70
import org.videolan.television.ui.compose.theme.BlackTransparent90
import org.videolan.television.ui.compose.theme.Grey900Transparent
import org.videolan.television.ui.compose.theme.Transparent
import org.videolan.television.ui.compose.theme.White
import org.videolan.television.ui.compose.theme.WhiteTransparent10
import org.videolan.television.ui.compose.theme.WhiteTransparent25
import org.videolan.television.ui.compose.theme.WhiteTransparent90
import org.videolan.television.ui.compose.utils.VlcPreview
import org.videolan.television.ui.compose.utils.fadingMarquee
import org.videolan.television.ui.compose.utils.rememberAudioCoverBitmap
import org.videolan.television.util.showParent
import org.videolan.television.viewmodel.MainActivityViewModel
import org.videolan.tools.KEY_AOUT
import org.videolan.tools.Settings
import org.videolan.tools.formatRateString
import org.videolan.vlc.PlaybackService
import org.videolan.vlc.R
import org.videolan.vlc.gui.dialogs.EqualizerFragmentDialog
import org.videolan.vlc.gui.dialogs.JumpToTimeDialog
import org.videolan.vlc.gui.dialogs.PlaybackSpeedDialog
import org.videolan.vlc.gui.dialogs.SavePlaylistDialog
import org.videolan.vlc.gui.dialogs.SelectChapterDialog
import org.videolan.vlc.gui.dialogs.SleepTimerDialog
import org.videolan.vlc.gui.helpers.UiTools
import org.videolan.vlc.gui.helpers.UiTools.addToPlaylist
import org.videolan.vlc.gui.helpers.getTvIconRes
import org.videolan.vlc.media.MediaUtils
import org.videolan.vlc.media.PlaylistManager
import org.videolan.vlc.util.TextUtils
import org.videolan.vlc.util.ThumbnailsProvider
import org.videolan.vlc.viewmodels.BookmarkModel
import org.videolan.vlc.viewmodels.PlaybackProgress
import org.videolan.vlc.viewmodels.PlayerState
import org.videolan.vlc.viewmodels.PlaylistModel
import kotlin.math.absoluteValue


@Composable
fun TVAudioPlayer(
    viewModel: MainActivityViewModel? = if (LocalInspectionMode.current) null else hiltViewModel(),
    playlistModel: PlaylistModel = viewModel(),
    bookmarkModel: BookmarkModel = viewModel()
) {
    val context = LocalContext.current
    val settings = remember { Settings.getInstance(context) }
    var showBlurredBackground by remember { mutableStateOf(settings.getBoolean(KEY_BLURRED_COVER_BACKGROUND, true)) }
    var showAudioControlsBottomSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Settings.audioControlsChanges.collect {
            showBlurredBackground = settings.getBoolean(KEY_BLURRED_COVER_BACKGROUND, true)
        }
    }

    var queueBackground by remember { mutableFloatStateOf(0F) }
    val density : Density = LocalDensity.current
    val dpValue = with(density){ queueBackground.toInt().toDp() }
    val editAudioQueue by viewModel?.editAudioQueue?.collectAsState() ?: remember { mutableStateOf(false) }
    val playQueueSize by animateFloatAsState(
        targetValue = if (editAudioQueue) 0.65f else 0.35f,
        label = "play_queue_size"
    )
    // Registered before the bookmarks one: Back closes the bookmarks first
    BackHandler(enabled = editAudioQueue) { viewModel?.toggleEditAudioQueue() }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarContent by viewModel?.snackBarFlow?.collectAsState() ?: remember { mutableStateOf(null) }
    LaunchedEffect(snackbarContent) {
        snackbarContent?.let { snackbarContent ->
            scope.launch {
                snackbarHostState.showSnackbar(snackbarContent.message, duration = snackbarContent.duration)
                viewModel?.showSnackbar(null)
            }
        }
    }
    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
    ) { contentPadding ->
        Box(Modifier
            .padding(contentPadding)
            .fillMaxSize()) {
            var blurredCover by remember { mutableStateOf<Bitmap?>(null) }

            if (showBlurredBackground) {
                blurredCover?.let {
                    Image(
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Grey900Transparent, BlendMode.SrcAtop)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .height(dpValue)
                    .fillMaxWidth(playQueueSize)
                    .background(BlackTransparent50)
                    .align(Alignment.TopEnd),
            ) {
            AudioPlayQueue(playlistModel, viewModel)
            }

            Column {
                Row(
                    Modifier
                        .weight(1F)
                        .fillMaxWidth()
                ) {
                Box(Modifier.weight(1f - playQueueSize)) {
                        AudioCover({
                            blurredCover = it
                        }, playlistModel)
                    }
                    Box(
                        Modifier
                        .weight(playQueueSize)
                    )
                }
                Column(Modifier.padding(horizontal = 32.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        AudioPlayerControls({
                            queueBackground = it
                        }, playlistModel, viewModel, onShowAudioControls = {
                            showAudioControlsBottomSheet = true
                        })
                    }
                }
            }

            AudioPlayerChips(playlistModel)

            Box(
                modifier = Modifier
                    .height(dpValue)
                    .fillMaxWidth()
                    .align(Alignment.TopEnd),
                contentAlignment = Alignment.BottomCenter
            ) {
                Bookmarks(bookmarkModel, playlistModel)
            }

            if (showAudioControlsBottomSheet) {
                AudioControlsBottomSheet(
                    onDismissRequest = { showAudioControlsBottomSheet = false }
                )
            }
        }
    }
}

@Composable
fun Bookmarks(bookmarkModel: BookmarkModel = viewModel(), viewModel: PlaylistModel = viewModel()) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val settings = remember { Settings.getInstance(context) }
    val showBookmarks = viewModel.showBookmarks.observeAsState()
    val bookmarkList = bookmarkModel.dataset.observeAsState()

    val showBookmarkButtons by produceState(initialValue = settings.getBoolean(KEY_AUDIO_SHOW_BOOKMARK_BUTTONS, true)) {
        Settings.audioControlsChanges.collect {
            value = settings.getBoolean(KEY_AUDIO_SHOW_BOOKMARK_BUTTONS, true)
        }
    }
    val showBookmarkMarkers by produceState(initialValue = settings.getBoolean(KEY_AUDIO_SHOW_BOOKMARK_MARKERS, true)) {
        Settings.audioControlsChanges.collect {
            value = settings.getBoolean(KEY_AUDIO_SHOW_BOOKMARK_MARKERS, true)
        }
    }

    if (showBookmarks.value == true) {
        BackHandler { viewModel.showBookmarks.value = false }
        val closeFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { closeFocusRequester.requestFocus() }
        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                modifier = Modifier
                    .padding(top = 32.dp)
                    .fillMaxWidth(0.6F)
                    .weight(1f)
                    .focusGroup()
                    .background(BlackTransparent90)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                        .background(Black),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LabeledIconButton(
                        stringResource(R.string.close),
                        painterResource = painterResource(R.drawable.ic_close_up),
                        onClick = {
                            viewModel.showBookmarks.value = false
                        },
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .focusRequester(closeFocusRequester),
                    )
                    Text(stringResource(R.string.bookmarks), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    LabeledIconButton(
                        stringResource(R.string.add_bookmark),
                        painterResource = painterResource(R.drawable.ic_add),
                        onClick = {
                            bookmarkModel.addBookmark(context)
                        },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                bookmarkList.value?.let { bookmarks ->
                    LazyColumn(modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)) {
                        items(count = bookmarks.size) { index ->
                            BookmarkItem(bookmarks[index])
                        }
                    }
                }
                if (showBookmarkButtons) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        LabeledIconButton(
                            stringResource(R.string.previous_bookmark),
                            painterResource = painterResource(R.drawable.ic_player_bookmark_previous),
                            onClick = {
                                bookmarkModel.findPrevious()?.let {
                                    bookmarkModel.service?.setTime(it.time)
                                }
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                            tint = White
                        )
                        AudioJumpButton(forward = false, viewModel = viewModel)

                        AudioJumpButton(forward = true, viewModel = viewModel)

                        LabeledIconButton(
                            stringResource(R.string.next_bookmark),
                            painterResource = painterResource(R.drawable.ic_player_bookmark_next),
                            onClick = {
                                bookmarkModel.findNext()?.let {
                                    bookmarkModel.service?.setTime(it.time)
                                }
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                            tint = White
                        )
                    }
                }
            }
            if (showBookmarkMarkers) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp),
                    contentAlignment = Alignment.Center
                ) {

                    //background
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6F)
                            .fillMaxHeight()
                            .background(BlackTransparent90)
                    )
                    BoxWithConstraints (
                        modifier = Modifier
                            .padding(horizontal = 32.dp)
                            .fillMaxWidth()
                            .fillMaxHeight()
                    ) {
                        val boxWithConstraintsScope = this
                        val containerWidth = boxWithConstraintsScope.maxWidth.value - 16
                        viewModel.service?.currentMediaWrapper?.length?.let { mediaLength ->
                            bookmarkList.value?.forEach { bookmark ->
                                Icon(
                                    painterResource(R.drawable.ic_bookmark_marker),
                                    contentDescription = "",
                                    tint = White,
                                    modifier = Modifier
                                        .offset(x = (bookmark.time.toFloat() * containerWidth / mediaLength.toFloat()).dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudioPlayerChips(viewModel: PlaylistModel = viewModel()) {
    Row(Modifier.padding(top = 32.dp, start = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val context = LocalContext.current

        val playbackSpeed = viewModel.speed.observeAsState()
        playbackSpeed.value?.let { speed ->
            if (speed != 1.0f) {
                AudioPlayerChip(speed.formatRateString(), R.drawable.ic_speed, {
                    PlaybackSpeedDialog.newInstance().show((context as FragmentActivity).supportFragmentManager, "playback_speed")
                })
            }
        }

        val sleepTimerValue = PlaybackService.playerSleepTime.observeAsState()
        if (sleepTimerValue.value != null) {
            AudioPlayerChip(DateFormat.getTimeFormat(context).format(sleepTimerValue.value!!.time), R.drawable.ic_sleep, {
                SleepTimerDialog.newInstance().show((context as FragmentActivity).supportFragmentManager, "sleep")
            })
        }
    }
}

@Composable
fun AudioPlayerChip(text: String, icon: Int, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .onFocusChanged {
                isFocused = it.isFocused
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onClick()

            }
            .background(if (isFocused) WhiteTransparent90 else BlackTransparent70, RoundedCornerShape(50))
            .padding(4.dp)
    ) {
        Icon(
            painterResource(icon),
            contentDescription = stringResource(R.string.sleep_title),
            modifier = Modifier.size(24.dp),
            tint = if (isFocused) Black else White
        )
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp),
            color = if (isFocused) Black else White
        )
    }
}

@Composable
fun AudioCover(coverListener:(Bitmap?) -> Unit, viewModel: PlaylistModel = viewModel()) {
    val playerState = viewModel.playerState.observeAsState()
    val artworkUrl = viewModel.currentMediaWrapper?.artworkURL
    val bitmap = rememberAudioCoverBitmap(artworkUrl, 300)

    LaunchedEffect(bitmap) {
        if (bitmap != null) {
            val blurred = withContext(Dispatchers.IO) {
                UiTools.blurBitmap(bitmap, 15F)
            }
            coverListener(blurred)
        } else if (artworkUrl == null) {
            coverListener(null)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = viewModel.currentMediaWrapper?.title ?: "",
                modifier = Modifier
                    .size(200.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        } else {
            Image(
                painterResource(R.drawable.ic_song_big),
                contentDescription = "",
                modifier = Modifier
                    .size(200.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        ChapterSwitcher()

        Text(
            playerState.value?.title ?: "",
            modifier = Modifier
                .fadingMarquee(),
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineSmall.copy(
                shadow = Shadow(
                    color = Black, offset = Offset(0.0f, 0.0f), blurRadius = 3f
                )
            )
        )
        Text(
            TextUtils.separatedString(viewModel.artist, viewModel.album),
            modifier = Modifier
                .padding(top = 4.dp)
                .fadingMarquee(),
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge.copy(
                shadow = Shadow(
                    color = Black, offset = Offset(0.0f, 0.0f), blurRadius = 3f
                )
            )
        )
    }
}

@Composable
fun ChapterSwitcher(viewModel: PlaylistModel = viewModel()) {
    val context = LocalContext.current
    val settings = remember { Settings.getInstance(context) }
    val showChapterButtons by produceState(initialValue = settings.getBoolean(KEY_AUDIO_SHOW_CHAPTER_BUTTONS, true)) {
        Settings.audioControlsChanges.collect {
            value = settings.getBoolean(KEY_AUDIO_SHOW_CHAPTER_BUTTONS, true)
        }
    }
    if (!showChapterButtons) return

    viewModel.service?.let { service ->
        var chapters by remember(service) { mutableStateOf<List<MediaPlayer.Chapter>?>(null) }
        var chapterId by remember(service) { mutableIntStateOf(-1) }
        LaunchedEffect(service) {
            var mediaUri: Uri? = null
            // Chapters may not be parsed yet when the media changes: retry until they are available
            merge(viewModel.dataset.asFlow(), viewModel.progress.asFlow()).collect {
                val uri = viewModel.currentMediaWrapper?.uri
                if (uri != mediaUri || chapters.isNullOrEmpty()) {
                    mediaUri = uri
                    chapters = service.getChapters(-1)?.toList()
                }
                chapterId = service.chapterIdx
            }
        }

        if (!chapters.isNullOrEmpty())
            Row(
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LabeledIconButton(
                    stringResource(R.string.previous_chapter),
                    painterResource = painterResource(R.drawable.ic_previous_chapter),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    val chapterIdx = service.chapterIdx
                    chapters?.getOrNull(chapterIdx)?.let { chapter ->
                        // Go to the previous chapter in the first 5 seconds, else restart the current one
                        service.chapterIdx = if (chapter.timeOffset + 5000 > service.getTime())
                            (chapterIdx - 1).coerceAtLeast(0)
                        else
                            chapterIdx
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                chapters?.getOrNull(chapterId)?.name?.let { Text(it) }
                Spacer(modifier = Modifier.weight(1f))
                LabeledIconButton(
                    stringResource(R.string.next_chapter),
                    painterResource = painterResource(R.drawable.ic_next_chapter),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    chapters?.let {
                        val chapterIdx = service.chapterIdx
                        if (chapterIdx < it.size - 1) service.chapterIdx = chapterIdx + 1
                    }
                }
            }
    }

}

@Composable
fun AudioPlayQueue(viewModel: PlaylistModel = viewModel(), mainViewModel: MainActivityViewModel? = if (LocalInspectionMode.current) null else hiltViewModel()) {
    val queue = viewModel.dataset.observeAsState()
    val currentMedia = PlaylistManager.currentPlayedMedia.observeAsState()
    val listState = rememberLazyListState()
    val currentItemFocusRequester = remember { FocusRequester() }
    var columnHeight by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val density = LocalDensity.current
    val itemHeightPx = with(density) { 64.dp.toPx() }

    var initialScrollDone by remember { mutableStateOf(false) }
    LaunchedEffect(currentMedia.value) {
        // The queue has no height before its first layout: wait for it instead of skipping the scroll
        val height = snapshotFlow { columnHeight }.first { it > 0 }
        val position = viewModel.currentMediaPosition
        if (position == -1) return@LaunchedEffect
        val offset = -((height / 2) - (itemHeightPx / 2)).toInt()
        if (initialScrollDone) listState.animateScrollToItem(position, offset) else listState.scrollToItem(position, offset)
        initialScrollDone = true
    }

    queue.value?.let { queue ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .focusGroup()
                .focusProperties {
                    onEnter = { currentItemFocusRequester.requestFocus() }
                }
                .onGloballyPositioned {
                    columnHeight = it.size.height
                }
        ) {
            items(count = queue.size, key = { index -> "${queue[index].tag}" }) { index ->
                Box(modifier = Modifier.animateItem()) {
                    AudioPlayerQueueItem(queue, index, viewModel, mainViewModel, focusRequester = if (index == viewModel.currentMediaPosition) currentItemFocusRequester else null) { from, to ->
                        if (columnHeight > 0) {
                            scope.launch {
                                listState.animateScrollToItem(to, -((columnHeight / 2) - (itemHeightPx / 2)).toInt())
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudioPlayerQueueItem(queue: MutableList<MediaWrapper>, index: Int, viewModel: PlaylistModel = viewModel(), mainViewModel: MainActivityViewModel? = if (LocalInspectionMode.current) null else hiltViewModel(), focusRequester: FocusRequester? = null, onMove: (Int, Int) -> Unit = { _, _ -> }) {
    var isFocused by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val mapBitmap: MutableState<Pair<MediaLibraryItem, Bitmap?>?> = remember { mutableStateOf(null) }
    val item = queue[index]
    val currentMedia = PlaylistManager.currentPlayedMedia.observeAsState()
    var expanded by remember { mutableStateOf(false) }
    val invalidation by viewModel.itemInvalidation.collectAsState()
    val showControls by mainViewModel?.editAudioQueue?.collectAsState() ?: remember { mutableStateOf(false) }
    InvalidationComposable(invalidation?.takeIf { index in it.positions }?.version) {
        val localFocusRequester = remember { FocusRequester() }
        val itemFocusRequester = focusRequester ?: localFocusRequester
        Row(
            Modifier
                .focusRequester(itemFocusRequester)
                .onFocusChanged {
                    isFocused = it.hasFocus
                }
                .focusProperties {
                    //canFocus = !showControls
                    onExit = {
                        if (requestedFocusDirection == FocusDirection.Right) {
                            itemFocusRequester.requestFocus()
                        }
                    }
                }
                .height(64.dp)
                .combinedClickable(
                    enabled = !showControls,
                    onClick = { viewModel.play(index) },
                    onLongClick = {
                        expanded = true
                    },
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                )
                //.focusable(showControls)
                .background(
                    color = if (isFocused && !showControls) WhiteTransparent10 else Transparent,
                    shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .padding(8.dp)
                    .size(48.dp), contentAlignment = Alignment.Center
            ) {
                // Reading currentMedia recomposes this when the current media changes
                val isCurrent = currentMedia.value != null && viewModel.currentMediaPosition == index
                run {
                    if (!isCurrent)
                        if (mapBitmap.value?.second != null) {

                            Image(
                                bitmap = mapBitmap.value!!.second!!.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(1F)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = getTvIconRes(item)),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(1F)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(8.dp)
                            )
                            LaunchedEffect(key1 = "") {
                                coroutineScope.launch {
                                    item.let {
                                        if (item !is DummyItem)
                                            mapBitmap.value = Pair(item, ThumbnailsProvider.obtainBitmap(item = item, 320))
                                    }
                                }
                            }
                        }
                    else
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                                .background(BackgroundColorDarkTransparent50, RoundedCornerShape(4.dp)), contentAlignment = Alignment.BottomCenter
                        ) {
                            MiniVisualizer(MaterialTheme.colorScheme.secondary)
                        }
                }
            }
            val showTrackNumbers by Settings.audioShowTrackNumbers.observeAsState(false)
            if (showTrackNumbers) {
                Text(
                    text = if (item.trackNumber > 0) "${item.trackNumber}." else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .padding(start = 4.dp, end = 8.dp)
                        .widthIn(min = 20.dp)
                )
            }
            Column(
                modifier = Modifier
                    .wrapContentHeight()
                    .weight(1f)
                    .align(Alignment.CenterVertically)
            ) {
                Text(
                    item.title ?: "",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fadingMarquee(edgeWidth = 8.dp, marqueeOnlyOnFocus = true, isFocused = isFocused)
                )
                Text(
                    MediaUtils.getMediaSubtitle(item),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .fillMaxWidth()
                )

            }
            if (showControls) {
                LabeledIconButton(
                    stringResource(R.string.move_down),
                    painterResource = painterResource(R.drawable.ic_playlist_movedown),
                    tint = White
                ) {
                    if (index < queue.size - 1) {
                        viewModel.move(index, index + 1)
                        onMove(index, index + 1)
                    }
                }
                LabeledIconButton(
                    stringResource(R.string.move_up),
                    painterResource = painterResource(R.drawable.ic_playlist_moveup),
                    tint = White
                ) {
                    if (index > 0) {
                        viewModel.move(index, index - 1)
                        onMove(index, index - 1)
                    }
                }
                LabeledIconButton(
                    stringResource(R.string.remove),
                    painterResource = painterResource(R.drawable.ic_delete),
                    tint = White
                ) {
                    viewModel.remove(index)
                }
            }
            if (!showControls) {
                Row {
                    if (viewModel.service?.playlistManager?.stopAfter == index) {
                        Icon(
                            painterResource(R.drawable.ic_stop_after_this),
                            contentDescription = stringResource(R.string.stop_after_this),
                            modifier = Modifier
                                .padding(8.dp)
                                .size(16.dp),
                        )
                    }
                    if (item.isFavorite) {
                        Icon(
                            painterResource(R.drawable.ic_favorite),
                            contentDescription = stringResource(R.string.favorite),
                            modifier = Modifier
                                .padding(8.dp)
                                .size(16.dp),
                        )
                    }
                }
            }

            AudioPlayerQueueItemDropdown(expanded, item, index, onDismiss = {
                expanded = false
            }, viewModel)
        }
    }
}

@Composable
private fun AudioPlayerQueueItemDropdown(expanded: Boolean, item: MediaWrapper, index: Int, onDismiss: () -> Unit, viewModel: PlaylistModel = viewModel()) {
    val activity = LocalActivity.current
    val coroutineScope = rememberCoroutineScope()
    if (expanded) DropdownMenu(
        expanded = true,
        onDismissRequest = {
            onDismiss()
        }
    ) {
        Text(
            item.title,
            maxLines = 2,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .widthIn(0.dp, 250.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .focusable()
        )

        ItemOptionsLine(stringResource(R.string.info), R.drawable.ic_information) {
            MediaInfoActivity.start(activity!!, item.id, item.itemType)
            onDismiss()
        }
        // Streams and media not in the medialibrary have no album
        if (item.albumId > 0L) {
            ItemOptionsLine(stringResource(R.string.go_to_album), R.drawable.ic_album) {
                coroutineScope.launch(Dispatchers.IO) { item.album?.let { TvUtil.openAudioCategory(activity!!, it) } }
                onDismiss()
            }
            ItemOptionsLine(stringResource(R.string.go_to_artist), R.drawable.ic_no_artist) {
                coroutineScope.launch(Dispatchers.IO) { item.album?.retrieveAlbumArtist()?.let { TvUtil.openAudioCategory(activity!!, it) } }
                onDismiss()
            }
        }
        ItemOptionsLine(stringResource(R.string.add_to_playlist), R.drawable.ic_addtoplaylist) {
            (activity as FragmentActivity).addToPlaylist(item.tracks, SavePlaylistDialog.KEY_NEW_TRACKS)
            onDismiss()
        }
        if (!item.isFavorite)
            ItemOptionsLine(stringResource(R.string.favorites_add), R.drawable.ic_fav_add) {
                coroutineScope.launch { withContext(Dispatchers.IO) {
                    item.isFavorite = true
                    viewModel.invalidateItem(index)
                } }
                onDismiss()
            }
        else
            ItemOptionsLine(stringResource(R.string.favorites_remove), R.drawable.ic_fav_remove) {
                coroutineScope.launch { withContext(Dispatchers.IO) {
                    item.isFavorite = false
                    viewModel.invalidateItem(index)
                } }
                onDismiss()
            }
        ItemOptionsLine(stringResource(R.string.remove), R.drawable.ic_remove_from_playlist) {
            viewModel.remove(index)
            onDismiss()
        }
        ItemOptionsLine(stringResource(R.string.stop_after_this), R.drawable.ic_stop_after_this) {
            if (viewModel.service?.playlistManager?.stopAfter != index)
                viewModel.stopAfter(index)
            else
                viewModel.stopAfter(-1)
            onDismiss()
        }
        ItemOptionsLine(stringResource(R.string.browse_folder), R.drawable.ic_browse_parent) {
            (activity as FragmentActivity).showParent(item)
            onDismiss()
        }
    }
}

@Composable
fun AudioJumpButton(forward: Boolean, viewModel: PlaylistModel) {
    val activity = LocalActivity.current
    val jumpDelay by produceState(initialValue = Settings.audioJumpDelay) {
        Settings.audioControlsChanges.collect {
            value = Settings.audioJumpDelay
        }
    }
    LabeledIconButton(
        stringResource(if (forward) R.string.talkback_action_forward else R.string.talkback_action_rewind, jumpDelay),
        painterResource = painterResource(if (forward) R.drawable.ic_player_forward_10 else R.drawable.ic_player_rewind_10),
        tint = White,
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        viewModel.jump(forward = forward, long = false, activity!!)
    }
}

@Composable
fun AudioPlayerControls(progressCoordinates: (Float) -> Unit, viewModel: PlaylistModel = viewModel(), mainViewModel: MainActivityViewModel? = if (LocalInspectionMode.current) null else hiltViewModel(), onShowAudioControls: () -> Unit) {
    val playerState = viewModel.playerState.observeAsState()
    val repeatType = PlaylistManager.repeating.collectAsState()
    val shuffling = PlaylistManager.shuffling.collectAsState()


    AudioProgressBar({ progressCoordinates(it) }, viewModel)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.width(56.dp))
        Spacer(Modifier.weight(1.0f))

        LabeledIconButton(
            stringResource(R.string.shuffle_title),
            painterResource = painterResource(R.drawable.ic_shuffle_audio),
            tint = if (shuffling.value) MaterialTheme.colorScheme.secondary else White,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            viewModel.shuffle()
        }

        LabeledIconButton(
            stringResource(R.string.previous),
            painterResource = painterResource(R.drawable.ic_previous),
            tint = White,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            viewModel.previous()
        }

        AudioJumpButton(forward = false, viewModel = viewModel)

        LabeledIconButton(
            stringResource(R.string.air_action_play_pause),
            customImage = { tint ->
                PlayPause(
                    atEnd = playerState.value?.playing == true,
                    tint = tint
                )
            },
            tint = White,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            viewModel.togglePlayPause()
        }

        AudioJumpButton(forward = true, viewModel = viewModel)

        LabeledIconButton(
            stringResource(R.string.next),
            painterResource = painterResource(R.drawable.ic_next),
            tint = White,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            viewModel.next()
        }
        LabeledIconButton(
            stringResource(R.string.repeat_title),
            painterResource = when (repeatType.value) {
                PlaybackStateCompat.REPEAT_MODE_NONE -> painterResource(R.drawable.ic_repeat_audio)
                PlaybackStateCompat.REPEAT_MODE_ONE -> painterResource(R.drawable.ic_repeat_one_audio)
                else -> painterResource(R.drawable.ic_repeat_all_audio)
            },
            tint = if (repeatType.value != PlaybackStateCompat.REPEAT_MODE_NONE) MaterialTheme.colorScheme.secondary else White,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            when (viewModel.repeatType) {
                PlaybackStateCompat.REPEAT_MODE_NONE -> {
                    viewModel.repeatType = PlaybackStateCompat.REPEAT_MODE_ALL
                }

                PlaybackStateCompat.REPEAT_MODE_ALL -> {
                    viewModel.repeatType = PlaybackStateCompat.REPEAT_MODE_ONE
                }

                PlaybackStateCompat.REPEAT_MODE_ONE -> {
                    viewModel.repeatType = PlaybackStateCompat.REPEAT_MODE_NONE
                }
            }
        }
        Spacer(Modifier.weight(1.0f))
        AudioAdvancedOptions(viewModel, mainViewModel, onShowAudioControls)
    }
}

@Composable
fun AudioAdvancedOptions(viewModel: PlaylistModel = viewModel(), mainViewModel: MainActivityViewModel? = if (LocalInspectionMode.current) null else hiltViewModel(), onShowAudioControls: () -> Unit) {
    // Hoisted in the viewmodel so that the activity can open it from a key event
    var previewExpanded by remember { mutableStateOf(false) }
    val expanded = mainViewModel?.showAudioOptions?.collectAsState()?.value ?: previewExpanded
    val setExpanded: (Boolean) -> Unit = { show ->
        if (mainViewModel != null) mainViewModel.setShowAudioOptions(show) else previewExpanded = show
    }
    val activity = LocalActivity.current
    val context = LocalContext.current
    val settings = Settings.getInstance(context)
    Box{
        LabeledIconButton(
            stringResource(R.string.advanced_options),
            painterResource = painterResource(R.drawable.ic_more),
            tint = White,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            setExpanded(true)
        }

        if (expanded)
            DropdownMenu(
                expanded = true,
                onDismissRequest = { setExpanded(false) }
            ) {

                ItemOptionsLine(stringResource(R.string.edit_play_queue), R.drawable.ic_tv_browser_jumptoheader) {
                    mainViewModel?.toggleEditAudioQueue()
                    setExpanded(false)
                }
                ItemOptionsLine(stringResource(R.string.sleep_title), R.drawable.ic_sleep) {
                    SleepTimerDialog.newInstance().show((activity as FragmentActivity).supportFragmentManager, "sleep")
                    setExpanded(false)
                }
                ItemOptionsLine(stringResource(R.string.playback_speed), R.drawable.ic_speed) {
                    PlaybackSpeedDialog.newInstance().show((activity as FragmentActivity).supportFragmentManager, "playback_speed")
                    setExpanded(false)
                }
                ItemOptionsLine(stringResource(R.string.jump_to_time), R.drawable.ic_jumpto) {
                    JumpToTimeDialog.newInstance().show((activity as FragmentActivity).supportFragmentManager, "time")
                    setExpanded(false)
                }
                ItemOptionsLine(stringResource(R.string.equalizer), R.drawable.ic_equalizer) {
                    EqualizerFragmentDialog.newInstance().show((activity as FragmentActivity).supportFragmentManager, "equalizer")
                    setExpanded(false)
                }
                ItemOptionsLine(stringResource(R.string.bookmarks), R.drawable.ic_bookmark) {
                    viewModel.showBookmarks.value = true
                    setExpanded(false)
                }
                ItemOptionsLine(stringResource(R.string.playlist_save), R.drawable.ic_addtoplaylist) {
                    viewModel.service?.let {
                        (activity as FragmentActivity).addToPlaylist(it.media)
                    }
                    setExpanded(false)
                }
                val chaptersCount = viewModel.service?.getChapters(-1)?.size ?: 0
                if (chaptersCount > 1)
                    ItemOptionsLine(stringResource(R.string.go_to_chapter), R.drawable.ic_chapter) {
                        SelectChapterDialog.newInstance().show((activity as FragmentActivity).supportFragmentManager, "select_chapter")
                        setExpanded(false)
                    }
                if (viewModel.service?.playlistManager?.player?.canDoPassthrough() == true && settings.getString(KEY_AOUT, "0") != "2") {
                    val enabled = VLCOptions.isAudioDigitalOutputEnabled(settings)
                    ItemOptionsLine(
                        stringResource(R.string.audio_digital_title),
                        if (enabled) R.drawable.ic_passthrough_on else R.drawable.ic_passthrough,
                        enabled = enabled
                    ) {
                        val enabled = !VLCOptions.isAudioDigitalOutputEnabled(settings)
                        val toast by lazy(LazyThreadSafetyMode.NONE) { Toast.makeText(activity, "", Toast.LENGTH_SHORT) }
                        if (viewModel.service?.setAudioDigitalOutputEnabled(enabled) == true) {
                            VLCOptions.setAudioDigitalOutputEnabled(settings, enabled)
                            toast.setText(if (enabled) R.string.audio_digital_output_enabled else R.string.audio_digital_output_disabled)
                        } else
                            toast.setText(R.string.audio_digital_failed)
                        toast.show()
                        setExpanded(false)
                    }
                }
                ItemOptionsLine(stringResource(R.string.controls_setting), R.drawable.ic_audio_controls) {
                    onShowAudioControls()
                    setExpanded(false)
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioProgressBar(progressCoordinates: (Float) -> Unit, viewModel: PlaylistModel = viewModel()) {
    val progress by viewModel.progress.observeAsState()
    var isDragging by remember { mutableStateOf(false) }
    var isDraggingForward by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val currentProgress = progress?.let { if (it.length > 0L) it.time.toFloat() / it.length else 0f } ?: 0f
    var draggingPosition by remember { mutableFloatStateOf(currentProgress) }

    // Synchronize draggingPosition with actual progress when not dragging
    if (!isDragging) {
        draggingPosition = currentProgress
    }

    Row(Modifier.fillMaxWidth()) {
        Text(progress?.timeText ?: "")
        Spacer(Modifier.weight(1.0f))
        Text(progress?.lengthText ?: "")
    }

    Slider(
        value = draggingPosition,
        onValueChange = {
            isDragging = true
            draggingPosition = it
        },
        onValueChangeFinished = {
            if (isDragging) {
                progress?.let {
                    // move forward/backward for at least 1 second
                    var newTime = (draggingPosition * it.length).toLong()
                    val currentTime = viewModel.getTime()
                    if ((newTime - currentTime).absoluteValue < 1000) newTime = if (isDraggingForward) currentTime + 1000 else currentTime - 1000
                    viewModel.setTime(newTime)
                }
                isDragging = false
            }
        },
        modifier = Modifier
            .padding(0.dp)
            .fillMaxWidth()
            .heightIn(max = 18.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .onGloballyPositioned {
                progressCoordinates(it.positionInRoot().y + (it.size.height / 2) - 3.dp.value)
            }
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown) {
                    when (it.key) {
                        Key.DirectionUp -> {
                            focusManager.moveFocus(FocusDirection.Up)
                            true
                        }

                        Key.DirectionDown -> {
                            focusManager.moveFocus(FocusDirection.Down)
                            true
                        }

                        Key.DirectionLeft -> {
                            isDraggingForward = false
                            false
                        }

                        Key.DirectionRight -> {
                            isDraggingForward = true
                            false
                        }

                        else -> false
                    }
                } else false
            },
        thumb = {
            Label(
                label = {
                    PlainTooltip(
                        modifier = Modifier
                            .sizeIn(45.dp, 25.dp)
                            .wrapContentWidth(),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        progress?.let {
                            Text(Tools.millisToString((it.length.toFloat() * currentProgress).toLong()))
                        }
                    }
                },
                isPersistent = isFocused,
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .scale(if (isFocused || isDragging) 1F else 0.8F)
                        .background(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = RoundedCornerShape(20.dp)

                        )
                )
            }
        },
        track = { sliderState ->
            SliderDefaults.Track(
                sliderState = sliderState,
                thumbTrackGapSize = 0.dp,
                modifier = Modifier.height(6.dp),
                colors = SliderDefaults.colors(
                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                    inactiveTrackColor = WhiteTransparent25,
                ),
                drawStopIndicator = null,
            )
        }
    )
}

@Preview(device = "id:tv_1080p")
@Composable
fun TVAudioPlayerPreview() {
    VlcPreview { context ->
        org.videolan.medialibrary.MLContextTools.getInstance().setContext(context)
        val playlist = StubPlaylist(
            1L, "Sample Playlist", 5, 1800000L, 0, 5, 0, 0, false
        )
        val tracks = (1..5).map {
            StubMediaWrapper(
                it.toLong(), "file:///track$it.mp3", 0L, 0f, 300000L,
                MediaWrapper.TYPE_AUDIO,
                "Track $it", "track$it.mp3", 1L, 1L, "Sample Artist", "Genre",
                1L, "Sample Album", "Sample Artist", 0, 0, "", 0, 0, it, 1,
                0L, 0L, false, false, 2024, true, 0L
            ).apply { tag = "tag_$it" }
        }

        val mockPlaylistModel = remember {
            object : PlaylistModel() {
                override val artist: String = "Sample Artist"
                override val album: String = "Sample Album"
                override val currentMediaWrapper: MediaWrapper = tracks[0]
            }.apply {
                dataset.value = tracks.toMutableList()
                progress.value = PlaybackProgress(30000L, 300000L, "00:30", "05:00")
                speed.value = 1.0f
                playerState.value = PlayerState(true, "Track 1", "Sample Artist")
            }
        }

        TVAudioPlayer(playlistModel = mockPlaylistModel)
    }
}
