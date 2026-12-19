package com.github.codeworkscreativehub.mlauncher.style

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// Header colors
val textLightHeader = Color(0xFF7F7F7F) // nook: Ramen faint (section labels)
val textDarkHeader = Color(0xFF651FFF)

// Base colors
val textLightTop = Color(0xFFF2F2F2) // nook: Ramen ink
val textDarkTop = Color(0xFF000000)  // black

// Adjusted bottom colors
val textLightBottom = lerp(textLightTop, textDarkTop, 0.2f) // slightly darker
val textDarkBottom = lerp(textDarkTop, textLightTop, 0.2f)   // slightly lighter

// Gray
val textGray = Color(0xFF7F7F7F) // nook: Ramen faint

// Enabled / Disabled colors
val textEnabled = Color(0xFF5BE37D)  // nook: Ramen green (on)
val textDisabled = Color(0xFFA8A8A8) // nook: Ramen muted (off; red means stop)
