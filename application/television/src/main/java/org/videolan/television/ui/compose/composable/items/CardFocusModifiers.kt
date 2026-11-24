/*
 * ************************************************************************
 *  CardFocusModifiers.kt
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

package org.videolan.television.ui.compose.composable.items

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

/*
 * The card focus animations are read in the draw and layer phases only,
 * so that a focus change doesn't recompose the card on every animation frame
 */

/**
 * Scales the card and draws its shadow
 * @param scale the animated card scale
 * @param alpha the animated shadow alpha
 * @param elevation the animated shadow elevation
 * @param shape the card shape
 */
internal fun Modifier.cardShadowLayer(scale: () -> Float, alpha: () -> Float, elevation: () -> Dp, shape: Shape) = graphicsLayer {
    scaleX = scale()
    scaleY = scale()
    this.alpha = alpha()
    shadowElevation = elevation().toPx()
    this.shape = shape
}

/**
 * Draws the card background behind its content and the card border over it
 * @param cornerRadius the card corner radius
 * @param borderWidth the border width
 * @param containerColor the animated background color
 * @param borderColor the animated border color. The border isn't drawn when it's transparent
 */
internal fun Modifier.cardBackgroundAndBorder(cornerRadius: Dp, borderWidth: Dp, containerColor: () -> Color, borderColor: () -> Color) = drawWithContent {
    val radius = cornerRadius.toPx()
    drawRoundRect(containerColor(), cornerRadius = CornerRadius(radius))
    drawContent()
    val border = borderColor()
    if (border.alpha > 0.01f) {
        val stroke = borderWidth.toPx()
        val inset = stroke / 2
        drawRoundRect(
            color = border,
            topLeft = Offset(inset, inset),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(radius - inset),
            style = Stroke(stroke)
        )
    }
}
