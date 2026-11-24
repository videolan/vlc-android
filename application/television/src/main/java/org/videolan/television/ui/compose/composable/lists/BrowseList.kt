/*
 * ************************************************************************
 *  BrowseList.kt
 * *************************************************************************
 * Copyright © 2025 VLC authors and VideoLAN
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

package org.videolan.television.ui.compose.composable.lists

import android.app.Application
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.medialibrary.interfaces.media.MediaWrapper
import org.videolan.medialibrary.media.DummyItem
import org.videolan.medialibrary.media.MediaLibraryItem
import org.videolan.resources.HEADER_SERVER
import org.videolan.television.R
import org.videolan.television.ui.MediaInfoActivity
import org.videolan.television.ui.TvUtil
import org.videolan.television.ui.compose.composable.components.ContentLine
import org.videolan.television.ui.compose.composable.components.CtxClickListenerEffect
import org.videolan.television.ui.compose.composable.components.LocalCtxMenuContext
import org.videolan.television.ui.compose.utils.TvContentLineBringIntoViewSpec
import org.videolan.television.viewmodel.CtxMenuContext
import org.videolan.television.viewmodel.MainActivityViewModel
import org.videolan.television.viewmodel.SnackbarContent
import org.videolan.tools.NetworkMonitor
import org.videolan.vlc.BuildConfig
import org.videolan.vlc.gui.dialogs.SavePlaylistDialog
import org.videolan.vlc.gui.helpers.UiTools.addToPlaylist
import org.videolan.vlc.media.MediaUtils
import org.videolan.vlc.util.ContextOption.CTX_ADD_TO_PLAYLIST
import org.videolan.vlc.util.ContextOption.CTX_APPEND
import org.videolan.vlc.util.ContextOption.CTX_FAV_ADD
import org.videolan.vlc.util.ContextOption.CTX_FAV_REMOVE
import org.videolan.vlc.util.ContextOption.CTX_INFORMATION
import org.videolan.vlc.util.ContextOption.CTX_PLAY
import org.videolan.vlc.util.ContextOption.CTX_PLAY_NEXT
import org.videolan.vlc.util.ContextOption.CTX_PLAY_SHUFFLE
import org.videolan.vlc.util.MediaListEntry
import org.videolan.vlc.viewmodels.browser.BrowserFavoritesModel
import org.videolan.vlc.viewmodels.browser.BrowserModel
import org.videolan.vlc.viewmodels.browser.NetworkModel
import org.videolan.vlc.viewmodels.browser.TYPE_STORAGE

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowseList(onFocusExit: () -> Unit, onFocusEnter: () -> Unit, mainActivityViewModel: MainActivityViewModel? = if (LocalInspectionMode.current) null else hiltViewModel()) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val coroutineScope = rememberCoroutineScope()
    val extras = MutableCreationExtras().apply {
        set(APPLICATION_KEY, context.applicationContext as Application)
    }
    val favoritesModel: BrowserFavoritesModel = viewModel(
        factory = BrowserFavoritesModel.Factory,
        extras = extras
    )

    val browserExtras = MutableCreationExtras().apply {
        set(APPLICATION_KEY, context.applicationContext as Application)
        set(BrowserModel.TYPE_KEY, TYPE_STORAGE)
        set(BrowserModel.URL_KEY, null)
        set(BrowserModel.SHOW_DUMMY_KEY, false)
    }
    val browserModel: BrowserModel = viewModel(
        factory = BrowserModel.Factory,
        extras = browserExtras
    )

    val networkExtras = MutableCreationExtras().apply {
        set(APPLICATION_KEY, context.applicationContext as Application)
        set(NetworkModel.URL_KEY, null)
        set(NetworkModel.MOCKED_KEY, null)
    }
    val networkModel: NetworkModel = viewModel(
        factory = NetworkModel.Factory,
        extras = networkExtras
    )

    val favorites by favoritesModel.favorites.observeAsState()
    val storages by browserModel.dataset.observeAsState()
    networkModel.dataset.convertToFlow()
    val networks = networkModel.dataset.datasetFlow.collectAsStateWithLifecycle()
    networks.value.forEach {
        if (BuildConfig.DEBUG) Log.d("NetworkDebug", "Network found: ${it.title} ${(it as MediaWrapper).uri}")
    }
    // Servers that aren't discovered (FTP, SFTP, NFS...) can only be added manually
    val connection by NetworkMonitor.getInstance(context).connectionFlow.collectAsStateWithLifecycle()
    val addServerTitle = stringResource(R.string.server_add_title)
    val addServerItem = remember(addServerTitle) { DummyItem(HEADER_SERVER, addServerTitle, null) }
    val networkItems = if (connection.connected && !connection.mobile) networks.value + addServerItem else networks.value

    CtxClickListenerEffect(mainActivityViewModel, MediaListEntry.BROWSER) { item, position, ctxMenuItem ->
        val showSnackbar: (String) -> Unit = {
            mainActivityViewModel?.showSnackbar(SnackbarContent(it))
        }
        when(ctxMenuItem.id) {
            CTX_PLAY -> MediaUtils.openMedia(activity, (item as MediaWrapper))
            CTX_PLAY_SHUFFLE -> TvUtil.playShuffled(activity!!, item)
            CTX_APPEND -> MediaUtils.appendMedia(activity!!, item.tracks, showSnackbar)
            CTX_PLAY_NEXT -> MediaUtils.insertNext(activity, item.tracks, showSnackbar)
            CTX_INFORMATION -> MediaInfoActivity.start(activity!!, item.id, item.itemType)
            CTX_ADD_TO_PLAYLIST -> (activity as FragmentActivity).addToPlaylist(item.tracks, SavePlaylistDialog.KEY_NEW_TRACKS)
            CTX_FAV_ADD, CTX_FAV_REMOVE -> coroutineScope.launch { withContext(Dispatchers.IO) { item.isFavorite = ctxMenuItem.id == CTX_FAV_ADD } }
            else -> {}
        }
    }


    CompositionLocalProvider(LocalBringIntoViewSpec provides TvContentLineBringIntoViewSpec) {
        Column(
            modifier = Modifier
                .focusProperties {
                    onExit = {
                        onFocusExit()
                    }
                    onEnter = {
                        onFocusEnter()
                    }
                }
                .verticalScroll(rememberScrollState())
                .padding(bottom = 96.dp)
                .focusGroup()
        ) {
            val activity = LocalActivity.current
            val onClick: (MediaLibraryItem, Int) -> Unit = { item, position ->
                TvUtil.openMedia(activity as FragmentActivity, item)
            }

            val favoritesModelDescriptionUpdates = favoritesModel.provider.descriptionUpdate.observeAsState()
            if (!favorites.isNullOrEmpty())
                CompositionLocalProvider(LocalCtxMenuContext provides CtxMenuContext(isRoot = true)) {
                    ContentLine(
                        favorites,
                        MediaListEntry.BROWSER,
                        false,
                        R.string.favorites,
                        titleFocusable = false,
                        spannableDescription = true,
                        descriptionUpdate = favoritesModelDescriptionUpdates.value,
                        onItemClick = { onClick(favorites!![it], it) })
                }

            val storagesModelDescriptionUpdates = browserModel.provider.descriptionUpdate.observeAsState()

            if (!storages.isNullOrEmpty())
                CompositionLocalProvider(LocalCtxMenuContext provides CtxMenuContext(isRoot = true)) {
                    ContentLine(
                        storages,
                        MediaListEntry.BROWSER,
                        false,
                        R.string.browser_storages,
                        titleFocusable = false,
                        spannableDescription = true,
                        descriptionUpdate = storagesModelDescriptionUpdates.value,
                        onItemClick = { onClick(storages!![it], it) })
                }
            if (networkItems.isNotEmpty())
                CompositionLocalProvider(LocalCtxMenuContext provides CtxMenuContext(isRoot = true)) {
                    ContentLine(
                        networkItems,
                        MediaListEntry.BROWSER,
                        false,
                        R.string.network_browsing,
                        titleFocusable = false,
                        browserRoot = true,
                        spannableDescription = true,
                        onItemClick = { index -> onClick(networkItems[index], index) })
                }
        }
    }
}