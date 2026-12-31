package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Single source of truth for Plumb layout spacing (strict multiples of 4dp).
 */
object PlumbSpace {
    val Xxs = 4.dp
    val Xs = 8.dp
    val Sm = 12.dp
    val Md = 16.dp
    val Lg = 20.dp
    val Xl = 24.dp
}

/**
 * Single source of truth for corner radii across cards, controls, badges, and sheets.
 */
object PlumbRadius {
    val Sm = 8.dp
    val Control = 14.dp
    val Card = 20.dp
    val Sheet = 24.dp

    val SmallShape = RoundedCornerShape(Sm)
    val ControlShape = RoundedCornerShape(Control)
    val CardShape = RoundedCornerShape(Card)
    val SheetShape = RoundedCornerShape(topStart = Sheet, topEnd = Sheet)
    val PillShape = CircleShape
}

/**
 * Single icon size ramp used across every screen and component.
 */
object PlumbIcon {
    val Sm = 16.dp
    val Md = 20.dp
    val Lg = 24.dp
}

/**
 * Standard component dimensions and stroke widths.
 */
object PlumbDimens {
    val Border = 1.dp
    val ButtonHeight = 48.dp
    val CompactButtonHeight = 40.dp
    val TouchTarget = 48.dp
    val MaxContentWidth = 640.dp
}
