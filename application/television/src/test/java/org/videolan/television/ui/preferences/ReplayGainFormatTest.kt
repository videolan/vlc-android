/*
 * ************************************************************************
 *  ReplayGainFormatTest.kt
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

package org.videolan.television.ui.preferences

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for [normalizeReplayGain].
 */
class ReplayGainFormatTest {

    @Test
    fun validValuesAreFormattedWithOneToFourDecimals() {
        assertEquals("3.0", normalizeReplayGain("3", "0.0"))
        assertEquals("-7.0", normalizeReplayGain("-7", "0.0"))
        assertEquals("1.25", normalizeReplayGain(" 1.25 ", "0.0"))
        assertEquals("1.2346", normalizeReplayGain("1.23456", "0.0"))
    }

    @Test
    fun invalidValuesFallBackToTheDefault() {
        assertEquals("-7.0", normalizeReplayGain("", "-7.0"))
        assertEquals("0.0", normalizeReplayGain("1,5", "0.0"))
        assertEquals("0.0", normalizeReplayGain("abc", "0.0"))
        assertEquals("0.0", normalizeReplayGain("NaN", "0.0"))
        assertEquals("0.0", normalizeReplayGain("Infinity", "0.0"))
    }

    @Test
    fun normalizedValueIsStable() {
        assertEquals("1.5", normalizeReplayGain(normalizeReplayGain("1.50", "0.0"), "0.0"))
    }
}
