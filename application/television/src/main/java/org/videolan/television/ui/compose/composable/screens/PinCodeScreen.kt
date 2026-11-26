/*
 * ************************************************************************
 *  PinCodeScreen.kt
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

package org.videolan.television.ui.compose.composable.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.videolan.television.ui.compose.theme.VlcTVSettingsTheme
import org.videolan.television.ui.preferences.VlcDialogButton
import org.videolan.vlc.R
import org.videolan.vlc.gui.PinCodeReason
import org.videolan.vlc.gui.PinStep

const val PIN_LENGTH = 4
private val KEY_SIZE = 56.dp
private val KEY_SPACING = 12.dp

/**
 * TV PIN screen: same content as the phone's PinCodeActivity, with a D-pad keypad
 *
 * @param reason why the PIN is asked
 * @param step the current step
 * @param pin the digits typed so far
 * @param unlocked the safe mode was unlocked: the tips are shown
 * @param onDigit a digit key was clicked
 * @param onDelete the backspace key was clicked
 * @param onNext the next button was clicked
 * @param onCancel the cancel button was clicked
 * @param onDone the done button of the tips was clicked
 */
@Composable
fun PinCodeScreen(
    reason: PinCodeReason,
    step: PinStep,
    pin: String,
    unlocked: Boolean,
    onDigit: (Int) -> Unit,
    onDelete: () -> Unit,
    onNext: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                horizontal = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_horizontal),
                vertical = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_vertical)
            )
    ) {
        if (unlocked) PinUnlocked(onDone) else PinEntry(reason, step, pin, onDigit, onDelete, onNext, onCancel)
    }
}

@Composable
private fun PinEntry(
    reason: PinCodeReason,
    step: PinStep,
    pin: String,
    onDigit: (Int) -> Unit,
    onDelete: () -> Unit,
    onNext: () -> Unit,
    onCancel: () -> Unit
) {
    val firstKeyFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstKeyFocusRequester.requestFocus() }
    }
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(
                id = when (reason) {
                    PinCodeReason.FIRST_CREATION -> R.string.pin_code_reason_create
                    PinCodeReason.MODIFY -> R.string.pin_code_reason_modify
                    else -> R.string.pin_code_reason_check
                }
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(id = step.title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(KEY_SPACING)) {
            repeat(PIN_LENGTH) { index -> PinDigit(filled = index < pin.length, current = index == pin.length) }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(KEY_SPACING)) {
            for (row in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(KEY_SPACING)) {
                    for (column in 1..3) {
                        val digit = row * 3 + column
                        PinKey(
                            onClick = { onDigit(digit) },
                            modifier = if (digit == 1) Modifier.focusRequester(firstKeyFocusRequester) else Modifier
                        ) { PinKeyText(digit.toString(), it) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(KEY_SPACING)) {
                PinKey(onClick = { onDigit(0) }) { PinKeyText("0", it) }
                PinKey(onClick = onDelete, width = KEY_SIZE * 2 + KEY_SPACING) {
                    PinKeyIcon(R.drawable.ic_backspace_white, stringResource(id = R.string.delete), it)
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            VlcDialogButton(text = stringResource(id = R.string.cancel), onClick = onCancel)
            Spacer(modifier = Modifier.weight(1f))
            // The PIN is sent as soon as its last digit is typed: the button is for a shorter one
            VlcDialogButton(
                text = stringResource(id = if (step == PinStep.RE_ENTER || step == PinStep.NO_MATCH) R.string.done else R.string.next),
                onClick = { if (pin.length == PIN_LENGTH) onNext() },
                isPrimary = true
            )
        }
    }
}

@Composable
private fun PinUnlocked(onDone: () -> Unit) {
    val doneFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { doneFocusRequester.requestFocus() }
    }
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(id = R.string.pin_unlock_success),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Icon(
            painter = painterResource(id = R.drawable.ic_pin_lock),
            contentDescription = null,
            tint = Color.Unspecified
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            VlcDialogButton(
                text = stringResource(id = R.string.done),
                onClick = onDone,
                isPrimary = true,
                focusRequester = doneFocusRequester
            )
        }
    }
}

/**
 * A PIN digit: a dot once typed, the next one to type is outlined
 */
@Composable
private fun PinDigit(filled: Boolean, current: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
        border = BorderStroke(2.dp, if (current) MaterialTheme.colorScheme.primary else Color.Transparent),
        modifier = Modifier.size(KEY_SIZE)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (filled) Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(MaterialTheme.colorScheme.onSurface, CircleShape)
            )
        }
    }
}

@Composable
private fun PinKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = KEY_SIZE,
    content: @Composable (Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(KEY_SIZE / 2),
        color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
        interactionSource = interactionSource,
        modifier = modifier
            .width(width)
            .height(KEY_SIZE)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content(if (isFocused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun PinKeyText(text: String, color: Color) = Text(
    text = text,
    fontSize = 22.sp,
    fontWeight = FontWeight.Medium,
    color = color
)

@Composable
private fun PinKeyIcon(@DrawableRes icon: Int, contentDescription: String, tint: Color) = Icon(
    painter = painterResource(id = icon),
    contentDescription = contentDescription,
    tint = tint,
    modifier = Modifier.size(24.dp)
)

private val PinStep.title
    get() = when (this) {
        PinStep.ENTER_NEW -> R.string.safe_mode_new_pin
        PinStep.RE_ENTER -> R.string.safe_mode_re_pin
        PinStep.NO_MATCH -> R.string.safe_mode_no_match
        PinStep.INVALID -> R.string.safe_mode_invalid_pin
        // Shown while the screen closes or switches to the tips
        PinStep.ENTER_EXISTING, PinStep.LOGIN_SUCCESS, PinStep.EXIT -> R.string.safe_mode_pin
    }

@Composable
private fun PinPreviewSurface(content: @Composable () -> Unit) = VlcTVSettingsTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Preview(device = "id:tv_1080p")
@Composable
private fun PinCodeScreenPreview() = VlcTVSettingsTheme {
    PinCodeScreen(
        reason = PinCodeReason.FIRST_CREATION,
        step = PinStep.RE_ENTER,
        pin = "12",
        unlocked = false,
        onDigit = {},
        onDelete = {},
        onNext = {},
        onCancel = {},
        onDone = {}
    )
}

@Preview(device = "id:tv_1080p")
@Composable
private fun PinEntryPreview() = VlcTVSettingsTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        PinEntry(
            reason = PinCodeReason.CHECK,
            step = PinStep.INVALID,
            pin = "",
            onDigit = {},
            onDelete = {},
            onNext = {},
            onCancel = {}
        )
    }
}

@Preview(device = "id:tv_1080p")
@Composable
private fun PinUnlockedPreview() = VlcTVSettingsTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        PinUnlocked(onDone = {})
    }
}

@Preview
@Composable
private fun PinDigitPreview() = PinPreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(KEY_SPACING)) {
        PinDigit(filled = true, current = false)
        PinDigit(filled = false, current = true)
        PinDigit(filled = false, current = false)
    }
}

@Preview
@Composable
private fun PinKeyPreview() = PinPreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(KEY_SPACING)) {
        PinKey(onClick = {}) { PinKeyText("5", it) }
        PinKey(onClick = {}, width = KEY_SIZE * 2 + KEY_SPACING) {
            PinKeyIcon(R.drawable.ic_backspace_white, "", it)
        }
    }
}

@Preview
@Composable
private fun PinKeyTextPreview() = PinPreviewSurface {
    PinKeyText("7", MaterialTheme.colorScheme.onSurface)
}

@Preview
@Composable
private fun PinKeyIconPreview() = PinPreviewSurface {
    PinKeyIcon(R.drawable.ic_backspace_white, "", MaterialTheme.colorScheme.onSurface)
}
