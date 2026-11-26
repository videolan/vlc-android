/*
 * ************************************************************************
 *  PinCodeTvActivity.kt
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

package org.videolan.television.ui

import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import org.videolan.television.ui.compose.composable.screens.PIN_LENGTH
import org.videolan.television.ui.compose.composable.screens.PinCodeScreen
import org.videolan.television.ui.compose.theme.VlcTVSettingsTheme
import org.videolan.vlc.gui.PIN_CODE_REASON
import org.videolan.vlc.gui.PinCodeReason
import org.videolan.vlc.gui.PinStep
import org.videolan.vlc.gui.SafeModeModel

private const val TAG = "VLC/PinCodeTvActivity"

/**
 * TV version of PinCodeActivity: same intent, same result, same PIN storage ([SafeModeModel])
 */
@AndroidEntryPoint
class PinCodeTvActivity : DefaultTvActivity() {

    private lateinit var reason: PinCodeReason
    private val model: SafeModeModel by viewModels { SafeModeModel.Factory(this, reason) }
    private var pin by mutableStateOf("")
    private var unlocked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        reason = PinCodeReason.entries.getOrNull(intent.getIntExtra(PIN_CODE_REASON, -1)) ?: run {
            Log.e(TAG, "No reason given")
            finish()
            return
        }

        model.step.observe(this) { step ->
            when {
                step == PinStep.EXIT -> finish()
                step in arrayOf(PinStep.INVALID, PinStep.ENTER_EXISTING) -> {}
                reason == PinCodeReason.CHECK -> {
                    setResult(RESULT_OK)
                    finish()
                }
                reason == PinCodeReason.UNLOCK -> {
                    setResult(RESULT_OK)
                    unlocked = true
                }
            }
        }

        setContent {
            VlcTVSettingsTheme {
                val step by model.step.observeAsState(PinStep.ENTER_EXISTING)
                PinCodeScreen(
                    reason = reason,
                    step = step,
                    pin = pin,
                    unlocked = unlocked,
                    onDigit = ::addDigit,
                    onDelete = ::deleteDigit,
                    onNext = ::next,
                    onCancel = ::finish,
                    onDone = ::finish
                )
            }
        }
    }

    private fun addDigit(digit: Int) {
        if (unlocked || pin.length >= PIN_LENGTH) return
        pin += digit
        if (pin.length == PIN_LENGTH) next()
    }

    private fun deleteDigit() {
        if (!unlocked) pin = pin.dropLast(1)
    }

    /**
     * Send the typed PIN to the model and clear it
     */
    private fun next() {
        val code = pin
        pin = ""
        if (model.step.value == PinStep.RE_ENTER || model.step.value == PinStep.NO_MATCH) {
            if (model.checkMatch(code)) {
                model.savePin(code)
                setResult(RESULT_OK)
                finish()
            }
            return
        }
        model.nextStep(code)
    }

    /**
     * Type the PIN with the remote / keyboard digits
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> addDigit(keyCode - KeyEvent.KEYCODE_0)
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> addDigit(keyCode - KeyEvent.KEYCODE_NUMPAD_0)
            KeyEvent.KEYCODE_DEL -> deleteDigit()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }
}
