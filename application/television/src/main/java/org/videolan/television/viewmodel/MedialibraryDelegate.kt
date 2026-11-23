/*
 * ************************************************************************
 *  MedialibraryDelegate.kt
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

package org.videolan.television.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.videolan.medialibrary.interfaces.Medialibrary
import org.videolan.resources.ACTION_DISCOVER_DEVICE
import org.videolan.resources.EXTRA_PATH
import org.videolan.resources.util.launchForeground
import org.videolan.tools.AppScope
import org.videolan.vlc.MediaParsingService
import org.videolan.vlc.ScanProgress
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Delegate class responsible for managing Media Library background tasks and storage detection.
 * It tracks scanning progress and handles notifications for new external storage devices.
 *
 * @property application The application context used for launching foreground services.
 */
@Singleton
class MedialibraryDelegate @Inject constructor(private val application: Application) {

    private val _newStorageDetected = MutableStateFlow<String?>(null)
    val newStorageDetected = _newStorageDetected.asStateFlow()

    private val _progress = MutableLiveData<ScanProgress?>(null)
    val progress: LiveData<ScanProgress?> = _progress

    // App wide state: collected once, for the application lifetime, as this class is a singleton
    init {
        AppScope.launch {
            MediaParsingService.progress.asFlow().collect {
                _progress.value = if (Medialibrary.getState().value == false) null else it
            }
        }
        AppScope.launch {
            Medialibrary.getState().asFlow().collect {
                if (!it) _progress.value = null
            }
        }
        AppScope.launch {
            MediaParsingService.newStorages.asFlow().collect { devices ->
                if (devices.isNullOrEmpty()) return@collect
                _newStorageDetected.value = devices.first()
                MediaParsingService.newStorages.value = null
            }
        }
    }

    /**
     * Accepts a new storage device and starts the discovery process.
     *
     * @param path The path to the new storage device.
     */
    fun acceptStorage(path: String) {
        val intent = Intent(ACTION_DISCOVER_DEVICE, null, application, MediaParsingService::class.java)
                .putExtra(EXTRA_PATH, path)
        application.launchForeground(intent)
        _newStorageDetected.value = null
    }

    /**
     * Declines a new storage device, dismissing the detection notification.
     */
    fun declineStorage() {
        _newStorageDetected.value = null
    }
}
