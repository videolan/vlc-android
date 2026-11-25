/*
 * ************************************************************************
 *  MainActivityViewModel.kt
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

package org.videolan.television.viewmodel

import android.app.Application
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.medialibrary.interfaces.Medialibrary
import org.videolan.medialibrary.interfaces.media.MediaWrapper
import org.videolan.medialibrary.media.DummyItem
import org.videolan.medialibrary.media.MediaLibraryItem
import org.videolan.resources.HEADER_ADD_STREAM
import org.videolan.resources.util.getFromMl
import org.videolan.tools.PLAYBACK_HISTORY
import org.videolan.tools.Settings
import org.videolan.vlc.R
import org.videolan.vlc.media.getAll
import org.videolan.vlc.util.Permissions
import javax.inject.Inject
import kotlin.collections.forEach
import kotlin.collections.isNullOrEmpty


@HiltViewModel
class MoreViewModel @Inject constructor(app: Application) : TvMediaViewModel(app) {


    val history: MutableLiveData<List<MediaLibraryItem>> = MutableLiveData()
    val streams: MutableLiveData<List<MediaLibraryItem>> = MutableLiveData()

    private val _streamsFlow: MutableStateFlow<List<MediaLibraryItem>?> = MutableStateFlow(null)
    val streamsFlow: StateFlow<List<MediaLibraryItem>?> = _streamsFlow.asStateFlow()

    val historyLoading = MutableLiveData(true)
    val streamsLoading = MutableLiveData(true)

    var historyLoaded = false
    var streamsLoaded = false
    var deletingMedia: MediaWrapper? = null

    /**
     * Reloads the history and the streams, as a playback done meanwhile changes them
     */
    fun refresh() = viewModelScope.launch {
        historyLoaded = false
        streamsLoaded = false
        launch { updateHistory() }
        launch { updateStreams() }
    }

    suspend fun updateHistory() {
        if (historyLoaded) return
        historyLoaded = true
        // Only the first load shows the placeholders: a reload keeps the current items until the new ones are there
        if (history.value == null) setLoading(historyLoading, true)
        // Playback history disabled: no history row, like master's TV
        if (!Settings.getInstance(getContext()).getBoolean(PLAYBACK_HISTORY, true)) {
            history.value = emptyList()
            setLoading(historyLoading, false)
            return
        }
        if (!Permissions.canReadStorage(getContext())) {
            showPermissionItem(history)
            return
        }
        getContext().getFromMl {
            history(Medialibrary.HISTORY_TYPE_LOCAL)
        }.let {
            history.value = mutableListOf<MediaWrapper>().apply {
                addAll(it)
            }
        }
        setLoading(historyLoading, false)
    }

    suspend fun updateStreams() {
        if (streamsLoaded) return
        streamsLoaded = true
        if (streams.value == null) setLoading(streamsLoading, true)
        if (!Permissions.canReadStorage(getContext())) {
            showPermissionItem(streams)
            return
        }
        getContext().getFromMl {
            history(Medialibrary.HISTORY_TYPE_NETWORK)
        }.let {
            streams.value = mutableListOf<MediaLibraryItem>().apply {
                add(DummyItem(HEADER_ADD_STREAM, getContext().getString(R.string.new_stream), ""))
                addAll(it)
            }
            _streamsFlow.emit(streams.value)
        }
        setLoading(streamsLoading, false)
    }

    fun delete() {
        deletingMedia?.let { media ->
            viewModelScope.launch {
                getContext().getFromMl { removeExternalMedia(media.id) }
                streamsLoaded = false
                updateStreams()
            }
        }
    }

    fun rename(media: MediaWrapper, name: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { media.rename(name) }
            updateStreams()
        }
    }

    fun invalidate(invalidateListener: () -> Unit) {
        viewModelScope.launch {
            streamsLoaded = false
            historyLoaded = false
            _streamsFlow.emit(null)
            launch { updateStreams() }
            launch { updateHistory() }
            delay(500)
            invalidateListener()
        }
    }
}