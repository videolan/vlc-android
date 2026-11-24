/*
 * ************************************************************************
 *  TvSettings.kt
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

package org.videolan.television.util

import androidx.lifecycle.MutableLiveData
import org.videolan.resources.AppContextProvider
import org.videolan.tools.Settings

const val KEY_MAIN_TAB = "main_tab"
const val KEY_AUDIO_TAB = "audio_tab"
const val KEY_VIDEO_TAB = "video_tab"
const val KEY_SIDE_PANEL_DISCOVERED = "side_panel_discovered"
const val KEY_AUDIO_PLAYER_PINNED = "audio_player_pinned"

/**
 * Settings state only used by the TV interface
 */
object TvSettings {
    /**
     * Whether the mini player stays expanded. Read from the preferences on first use
     */
    val audioPlayerPinned: MutableLiveData<Boolean> by lazy {
        MutableLiveData(Settings.getInstance(AppContextProvider.appContext).getBoolean(KEY_AUDIO_PLAYER_PINNED, false))
    }
}
