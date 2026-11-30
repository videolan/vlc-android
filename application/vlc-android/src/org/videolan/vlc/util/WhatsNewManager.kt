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

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import org.videolan.tools.KEY_SHOW_WHATS_NEW
import org.videolan.tools.Settings
import org.videolan.tools.putSingle
import org.videolan.vlc.BuildConfig
import org.videolan.vlc.gui.dialogs.WHATS_NEW_ANNOUNCEMENT
import org.videolan.vlc.gui.dialogs.WhatsNewDialog

/**
 * Decides when to show the announcements declared in WhatsNewAnnouncements.kt
 */
object WhatsNewManager {

    /**
     * The channel of this build. Dev builds use the nightly channel so that its announcement can be checked from the about screen
     */
    val channel: WhatsNewChannel
        get() = when {
            BuildConfig.BETA -> WhatsNewChannel.BETA
            BuildConfig.DEBUG -> WhatsNewChannel.NIGHTLY
            else -> WhatsNewChannel.RELEASE
        }

    /**
     * Get the announcement to show automatically, if any. In debuggable builds, only [WHATS_NEW_DEBUG_FORCED] is shown
     * (the nightly build type is the only non debuggable app using debug libraries)
     *
     * @param context the context used to read the preferences
     * @param tv true to only return announcements supported by the TV
     * @return the announcement to show or null
     */
    fun pendingAnnouncement(context: Context, tv: Boolean = false): WhatsNewAnnouncement? {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) return WHATS_NEW_DEBUG_FORCED
        val announcement = channel.current?.takeIf { !tv || it.showOnTv } ?: return null
        val preferences = Settings.getInstance(context)
        if (Settings.firstRun) {
            markAsShown(context)
            return null
        }
        if (!preferences.getBoolean(KEY_SHOW_WHATS_NEW, true)) return null
        if (preferences.getString(channel.lastShownKey, "") == announcement.id) return null
        return announcement
    }

    fun launchIfNeeded(activity: AppCompatActivity) {
        val announcement = pendingAnnouncement(activity) ?: return
        markAsShown(activity)
        show(activity, announcement)
    }

    /**
     * Show the current announcement of this channel (or the release one), even if it has already been shown
     */
    fun show(activity: AppCompatActivity, announcement: WhatsNewAnnouncement? = channel.current ?: WhatsNewChannel.RELEASE.current) {
        if (announcement == null) return
        WhatsNewDialog().apply {
            arguments = bundleOf(WHATS_NEW_ANNOUNCEMENT to announcement.name)
        }.show(activity.supportFragmentManager, "fragment_whats_new")
    }

    fun markAsShown(context: Context) {
        channel.current?.let { Settings.getInstance(context).putSingle(channel.lastShownKey, it.id) }
    }
}
