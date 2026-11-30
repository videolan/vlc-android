/*
 * ************************************************************************
 *  WhatsNewAnnouncements.kt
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

package org.videolan.vlc.util

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.videolan.tools.KEY_LAST_WHATS_NEW
import org.videolan.tools.KEY_LAST_WHATS_NEW_BETA
import org.videolan.tools.KEY_LAST_WHATS_NEW_NIGHTLY
import org.videolan.vlc.R

/*
 * Single source of truth for the what's new dialog.
 *
 * To add a message:
 * 1. add an entry to [WhatsNewAnnouncement] with a new id and its sections (strings go in the resources module)
 * 2. point the channel(s) that should show it to this entry in [WhatsNewChannel]
 * The mobile and TV dialogs render any announcement, nothing else has to change.
 */

/**
 * Debug only: the announcement set here is shown at every launch of a debuggable build (run from Android Studio),
 * bypassing all the checks (channel, first run, already shown, never show again, TV support).
 * Release and nightly builds are not debuggable and ignore it.
 */
val WHATS_NEW_DEBUG_FORCED: WhatsNewAnnouncement? = null

/**
 * Optional button of a section, only available on mobile
 *
 * @property label the button label
 */
enum class WhatsNewAction(@StringRes val label: Int = R.string.show_in_settings) {
    EQUALIZER,
    EXPORT_SETTINGS,
    ANDROID_AUTO_SETTINGS,
    SEND_FEEDBACK(R.string.send_feedback)
}

/**
 * A card of the what's new dialog
 *
 * @property icon the section icon
 * @property title the section title
 * @property text the section description
 * @property action the action of the section button, or null for no button
 */
data class WhatsNewSection(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val text: Int,
    val action: WhatsNewAction? = null
)

/**
 * Announcement shown in the what's new dialog
 *
 * @property id the value saved once the announcement has been shown. Never change it, or users will see it again
 * @property title the dialog title
 * @property titleArg the optional format argument of [title]
 * @property showOnTv true if the TV should show it too. Actions are not displayed on TV
 * @property sections the content of the dialog
 */
enum class WhatsNewAnnouncement(
    val id: String,
    @StringRes val title: Int,
    val titleArg: String? = null,
    val showOnTv: Boolean,
    val sections: List<WhatsNewSection>
) {
    RELEASE_3_7(
        id = "3.7",
        title = R.string.whats_new_title,
        titleArg = "3.7",
        showOnTv = false,
        sections = listOf(
            WhatsNewSection(R.drawable.ic_equalizer, R.string.equalizer, R.string.whats_new_37_equalizer_text, WhatsNewAction.EQUALIZER),
            WhatsNewSection(R.drawable.ic_whats_new_import_export, R.string.export_settings, R.string.whats_new_37_import_export, WhatsNewAction.EXPORT_SETTINGS),
            WhatsNewSection(R.drawable.ic_pref_android_auto, R.string.android_auto, R.string.whats_new_37_android_auto, WhatsNewAction.ANDROID_AUTO_SETTINGS)
        )
    ),
    NIGHTLY_COMPOSE_TV(
        id = "nightly_compose_tv",
        title = R.string.whats_new_nightly_title,
        showOnTv = true,
        sections = listOf(
            WhatsNewSection(R.drawable.ic_tv, R.string.whats_new_nightly_tv_title, R.string.whats_new_nightly_tv_text, WhatsNewAction.SEND_FEEDBACK),
            WhatsNewSection(R.drawable.ic_update, R.string.whats_new_nightly_vlc4_title, R.string.whats_new_nightly_vlc4_text)
        )
    )
}

/**
 * Distribution channel. Each channel has its own announcement and remembers separately which one was last shown
 *
 * @property lastShownKey the preference key storing the last shown announcement id
 * @property current the announcement to show for this channel, or null if there is nothing to announce
 */
enum class WhatsNewChannel(val lastShownKey: String, val current: WhatsNewAnnouncement?) {
    RELEASE(KEY_LAST_WHATS_NEW, WhatsNewAnnouncement.RELEASE_3_7),
    BETA(KEY_LAST_WHATS_NEW_BETA, null),
    NIGHTLY(KEY_LAST_WHATS_NEW_NIGHTLY, WhatsNewAnnouncement.NIGHTLY_COMPOSE_TV)
}
