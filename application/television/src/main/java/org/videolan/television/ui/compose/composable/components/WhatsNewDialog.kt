/*
 * ************************************************************************
 *  WhatsNewDialog.kt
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

package org.videolan.television.ui.compose.composable.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.videolan.television.ui.compose.theme.VlcTVTheme
import org.videolan.television.ui.preferences.VlcDialogButton
import org.videolan.vlc.R
import org.videolan.vlc.util.WhatsNewAnnouncement
import org.videolan.vlc.util.WhatsNewSection

/**
 * Displays a [WhatsNewAnnouncement]. The section actions are mobile only and are not displayed
 *
 * @param announcement the announcement to display
 * @param onDismiss called when the dialog is closed, with true if the user doesn't want to see it again
 */
@Composable
fun WhatsNewDialog(announcement: WhatsNewAnnouncement, onDismiss: (neverAgain: Boolean) -> Unit) {
    val okFocusRequester = remember { FocusRequester() }
    Dialog(onDismissRequest = { onDismiss(false) }) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { okFocusRequester.requestFocus() }
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(560.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(announcement.title, *listOfNotNull(announcement.titleArg).toTypedArray()),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(24.dp))
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    announcement.sections.forEach { WhatsNewSectionItem(it) }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    VlcDialogButton(
                        text = stringResource(id = R.string.whats_new_dont_show_again),
                        onClick = { onDismiss(true) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    VlcDialogButton(
                        text = stringResource(id = R.string.ok),
                        onClick = { onDismiss(false) },
                        isPrimary = true,
                        focusRequester = okFocusRequester
                    )
                }
            }
        }
    }
}

@Composable
private fun WhatsNewSectionItem(section: WhatsNewSection) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(id = section.icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(id = section.title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(id = section.text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }
}

@Preview(device = "id:tv_1080p")
@Composable
private fun WhatsNewDialogPreview() = VlcTVTheme {
    WhatsNewDialog(announcement = WhatsNewAnnouncement.NIGHTLY_COMPOSE_TV, onDismiss = {})
}

@Preview(widthDp = 560)
@Composable
private fun WhatsNewSectionItemPreview() = VlcTVTheme {
    Surface {
        WhatsNewSectionItem(WhatsNewAnnouncement.NIGHTLY_COMPOSE_TV.sections.first())
    }
}
