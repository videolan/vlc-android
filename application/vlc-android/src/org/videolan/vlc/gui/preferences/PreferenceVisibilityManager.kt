/*
 * ************************************************************************
 *  PreferenceVisibilityManager.kt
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

package org.videolan.vlc.gui.preferences

import android.content.SharedPreferences
import android.os.Build
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import androidx.preference.children
import org.videolan.libvlc.util.AndroidUtil
import org.videolan.resources.AndroidDevices
import org.videolan.tools.AUDIO_DUCKING
import org.videolan.tools.BROWSER_SHOW_HIDDEN_FILES
import org.videolan.tools.KEY_AOUT
import org.videolan.tools.KEY_APP_THEME
import org.videolan.tools.KEY_AUDIO_DIGITAL_OUTPUT
import org.videolan.tools.KEY_AUDIO_RESUME_CARD
import org.videolan.tools.KEY_AUDIO_TASK_REMOVED
import org.videolan.tools.KEY_ENABLE_CLONE_MODE
import org.videolan.tools.KEY_ENABLE_HEADSET_DETECTION
import org.videolan.tools.KEY_ENABLE_PLAY_ON_HEADSET_INSERTION
import org.videolan.tools.KEY_IGNORE_HEADSET_MEDIA_BUTTON_PRESSES
import org.videolan.tools.KEY_QUICK_PLAY
import org.videolan.tools.KEY_QUICK_PLAY_DEFAULT
import org.videolan.tools.KEY_REMOTE_ACCESS_INFO
import org.videolan.tools.KEY_SHOW_UPDATE
import org.videolan.tools.KEY_SUBTITLES_BACKGROUND
import org.videolan.tools.KEY_SUBTITLES_BACKGROUND_COLOR
import org.videolan.tools.KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY
import org.videolan.tools.KEY_SUBTITLES_OUTLINE
import org.videolan.tools.KEY_SUBTITLES_OUTLINE_COLOR
import org.videolan.tools.KEY_SUBTITLES_OUTLINE_COLOR_OPACITY
import org.videolan.tools.KEY_SUBTITLES_OUTLINE_SIZE
import org.videolan.tools.KEY_SUBTITLES_SHADOW
import org.videolan.tools.KEY_SUBTITLES_SHADOW_COLOR
import org.videolan.tools.KEY_SUBTITLES_SHADOW_COLOR_OPACITY
import org.videolan.tools.KEY_VIDEO_APP_SWITCH
import org.videolan.tools.LIST_TITLE_ELLIPSIZE
import org.videolan.tools.LOCKSCREEN_COVER
import org.videolan.tools.PLAYLIST_MODE_AUDIO
import org.videolan.tools.PLAYLIST_MODE_VIDEO
import org.videolan.tools.POPUP_FORCE_LEGACY
import org.videolan.tools.RESUME_PLAYBACK
import org.videolan.tools.SAVE_BRIGHTNESS
import org.videolan.tools.SCREEN_ORIENTATION
import org.videolan.tools.SHOW_SEEK_IN_COMPACT_NOTIFICATION
import org.videolan.tools.TV_FOLDERS_FIRST
import org.videolan.vlc.BuildConfig
import org.videolan.vlc.VlcMigrationHelper
import org.videolan.vlc.gui.preferences.PreferenceVisibilityManager.isPreferenceVisible
import org.videolan.vlc.util.FeatureFlag

object PreferenceVisibilityManager {

    /**
     * Return true if the preference should be visible
     *
     * @param key the preference key
     * @param sharedPreferences the [SharedPreferences] that is used for some conditions
     * @param forTv true it has been called from the TV UI
     */
    fun isPreferenceVisible(key:String?, sharedPreferences: SharedPreferences, forTv: Boolean = false) = when (key) {
        //hidden on TV
        KEY_QUICK_PLAY_DEFAULT, KEY_QUICK_PLAY, "secondary_display_category", "secondary_display_category_summary", KEY_ENABLE_CLONE_MODE, SAVE_BRIGHTNESS,
        KEY_APP_THEME, LIST_TITLE_ELLIPSIZE, KEY_ENABLE_HEADSET_DETECTION, KEY_ENABLE_PLAY_ON_HEADSET_INSERTION, KEY_IGNORE_HEADSET_MEDIA_BUTTON_PRESSES,
        "headset_prefs_category", KEY_AUDIO_RESUME_CARD, LOCKSCREEN_COVER, SHOW_SEEK_IN_COMPACT_NOTIFICATION,
        KEY_AUDIO_TASK_REMOVED, "casting_category", "android_auto_category", SCREEN_ORIENTATION, -> !forTv
        //only on TV
        TV_FOLDERS_FIRST, BROWSER_SHOW_HIDDEN_FILES, PLAYLIST_MODE_VIDEO, PLAYLIST_MODE_AUDIO, KEY_REMOTE_ACCESS_INFO -> forTv
        KEY_SHOW_UPDATE -> !forTv && BuildConfig.DEBUG
        KEY_VIDEO_APP_SWITCH -> !forTv || AndroidDevices.hasPiP
        AUDIO_DUCKING -> !AndroidUtil.isOOrLater
        POPUP_FORCE_LEGACY -> AndroidDevices.pipAllowed
        RESUME_PLAYBACK -> AndroidDevices.isPhone && !forTv
        KEY_AOUT -> VlcMigrationHelper.getAudioOutputFromDevice() == VlcMigrationHelper.AudioOutput.ALL
        KEY_AUDIO_DIGITAL_OUTPUT -> sharedPreferences.getString(KEY_AOUT, "0") != "2"
        KEY_SUBTITLES_BACKGROUND_COLOR, KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY -> sharedPreferences.getBoolean(KEY_SUBTITLES_BACKGROUND, false)
        KEY_SUBTITLES_SHADOW_COLOR, KEY_SUBTITLES_SHADOW_COLOR_OPACITY -> sharedPreferences.getBoolean(KEY_SUBTITLES_SHADOW, true)
        KEY_SUBTITLES_OUTLINE_COLOR, KEY_SUBTITLES_OUTLINE_COLOR_OPACITY -> sharedPreferences.getBoolean(KEY_SUBTITLES_OUTLINE, true)
        // Hidden on purpose since its introduction (0647a93c0f)
        KEY_SUBTITLES_OUTLINE_SIZE -> false
        "optional_features" -> FeatureFlag.entries.isNotEmpty()
        "remote_access_category" -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1
        "permissions_title", "permissions" -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1
        else -> true
    }

    /**
     * Manage preferences visibility by applying [isPreferenceVisible] on each item of the [preferenceScreen]
     *
     * @param settings the settings to pass to [isPreferenceVisible]
     * @param preferenceScreen the [PreferenceScreen] to loop into
     * @param forTv true it has been called from the TV UI
     */
    fun manageVisibility(settings: SharedPreferences, preferenceScreen: PreferenceScreen, forTv: Boolean) {
        preferenceScreen.children.forEach {
            it.isVisible = isPreferenceVisible(it.key, settings, forTv)
            if (it is PreferenceCategory) {
                it.children.forEach { child ->
                    child.isVisible = isPreferenceVisible(child.key, settings, forTv)
                }
            }

        }
    }
}