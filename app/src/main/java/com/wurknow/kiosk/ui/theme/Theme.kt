package com.wurknow.kiosk.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Colours taken from the WurkNow web clock, so the tablet matches the existing product. */
object Brand {
    val Teal = Color(0xFF1D7A83)
    val TealLight = Color(0xFFE3F1F2)
    val Orange = Color(0xFFC96D17)
    val Maroon = Color(0xFF8C2A55)
    val Red = Color(0xFFB23A2C)
    val Green = Color(0xFF2F7D32)
    val GreenLight = Color(0xFFE6F2E6)
    val Amber = Color(0xFFB7791F)
    val AmberLight = Color(0xFFFFF4E0)
    val Background = Color(0xFFF6F7F6)
    val Card = Color(0xFFFFFFFF)
    val Border = Color(0xFFE1E4E2)
    val Text = Color(0xFF1F2A2C)
    val Muted = Color(0xFF66706F)
}

@Composable
fun KioskTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Brand.Teal,
            onPrimary = Color.White,
            secondary = Brand.Orange,
            background = Brand.Background,
            surface = Brand.Card,
            onSurface = Brand.Text,
            error = Brand.Red,
        ),
        content = content,
    )
}
