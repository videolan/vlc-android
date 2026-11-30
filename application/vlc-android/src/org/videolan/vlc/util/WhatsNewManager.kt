/*
 * ************************************************************************
 *  WhatsNewManager.kt
 * *************************************************************************
 * Copyright © 2023 VLC authors and VideoLAN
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

package org.videolan.vlc.util

import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import org.videolan.tools.KEY_LAST_WHATS_NEW
import org.videolan.tools.KEY_SHOW_WHATS_NEW
import org.videolan.tools.Settings
import org.videolan.tools.putSingle
import org.videolan.vlc.gui.dialogs.WHATS_NEW_ANNOUNCEMENT
import org.videolan.vlc.gui.dialogs.WhatsNewDialog

/**
 * Decides when to show the announcements declared in WhatsNewAnnouncements.kt
 */
object WhatsNewManager {
    private val current = WhatsNewAnnouncement.RELEASE_3_7

    fun launchIfNeeded(context: AppCompatActivity) {
        val preferences = Settings.getInstance(context)
        val needed = preferences.getBoolean(KEY_SHOW_WHATS_NEW, true) && preferences.getString(KEY_LAST_WHATS_NEW, "") != current.id
        if (needed) {
            markAsShown(preferences)
            show(context)
        }
    }

    /**
     * Show an announcement, even if it has already been shown
     */
    fun show(activity: AppCompatActivity, announcement: WhatsNewAnnouncement = current) {
        WhatsNewDialog().apply {
            arguments = bundleOf(WHATS_NEW_ANNOUNCEMENT to announcement.name)
        }.show(activity.supportFragmentManager, "fragment_whats_new")
    }

    fun markAsShown(preferences: SharedPreferences) {
        preferences.putSingle(KEY_LAST_WHATS_NEW, current.id)
    }
}
