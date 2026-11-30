/*
 * ************************************************************************
 *  WhatsNewDialog.kt
 * *************************************************************************
 * Copyright © 2022 VLC authors and VideoLAN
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

package org.videolan.vlc.gui.dialogs

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
import kotlinx.coroutines.launch
import org.videolan.tools.KEY_SHOW_WHATS_NEW
import org.videolan.tools.Settings
import org.videolan.tools.putSingle
import org.videolan.vlc.databinding.DialogWhatsNewBinding
import org.videolan.vlc.databinding.ItemWhatsNewSectionBinding
import org.videolan.vlc.gui.EqualizerSettingsActivity
import org.videolan.vlc.gui.FeedbackActivity
import org.videolan.vlc.gui.preferences.PreferencesActivity
import org.videolan.vlc.util.WhatsNewAction
import org.videolan.vlc.util.WhatsNewAnnouncement

const val WHATS_NEW_ANNOUNCEMENT = "whats_new_announcement"

/**
 * Displays a [WhatsNewAnnouncement] passed in the [WHATS_NEW_ANNOUNCEMENT] argument
 */
class WhatsNewDialog : VLCBottomSheetDialogFragment() {
    override fun getDefaultState(): Int = STATE_EXPANDED

    override fun needToManageOrientation(): Boolean = false

    private lateinit var binding: DialogWhatsNewBinding

    override fun initialFocusedView(): View = binding.title

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val announcement = arguments?.getString(WHATS_NEW_ANNOUNCEMENT)?.let { name -> WhatsNewAnnouncement.entries.firstOrNull { it.name == name } }
            ?: WhatsNewAnnouncement.RELEASE_3_7
        binding = DialogWhatsNewBinding.inflate(layoutInflater, container, false)
        binding.title.text = getString(announcement.title, *listOfNotNull(announcement.titleArg).toTypedArray())
        announcement.sections.forEach { section ->
            val sectionBinding = ItemWhatsNewSectionBinding.inflate(layoutInflater, binding.sections, true)
            sectionBinding.icon.setImageResource(section.icon)
            sectionBinding.title.setText(section.title)
            sectionBinding.text.setText(section.text)
            sectionBinding.action.isVisible = section.action != null
            section.action?.let { action ->
                sectionBinding.action.setText(action.label)
                sectionBinding.action.setOnClickListener {
                    lifecycleScope.launch {
                        run(action)
                        dismiss()
                    }
                }
            }
        }
        binding.neverAgain.setOnCheckedChangeListener { _, isChecked ->
            Settings.getInstance(requireActivity()).putSingle(KEY_SHOW_WHATS_NEW, !isChecked)
        }
        return binding.root
    }

    private suspend fun run(action: WhatsNewAction) {
        val activity = requireActivity()
        when (action) {
            WhatsNewAction.EQUALIZER -> startActivity(Intent(activity.applicationContext, EqualizerSettingsActivity::class.java))
            WhatsNewAction.EXPORT_SETTINGS -> PreferencesActivity.launchWithPref(activity, "export_settings")
            WhatsNewAction.ANDROID_AUTO_SETTINGS -> PreferencesActivity.launchWithPref(activity, "playback_speed_audio_global")
            WhatsNewAction.SEND_FEEDBACK -> startActivity(Intent(activity, FeedbackActivity::class.java))
        }
    }
}
