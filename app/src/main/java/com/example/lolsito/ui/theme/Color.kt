package com.example.lolsito.ui.theme

import androidx.compose.ui.graphics.Color

// Black surfaces with one red accent. Contrast: white on Red 4.9, Red on Black 4.3 (fine for bold
// text and components), RedText on Black 6.5 and on the Surface 5.9, TextSecondary on Black 8.3,
// Outline on Black 3.9 and on a card 3.5 (the edge of a control needs 3).
val Black = Color(0xFF000000)
val Surface = Color(0xFF0D0D0D)
val SurfaceContainer = Color(0xFF141414)
val SurfaceContainerHigh = Color(0xFF1C1C1C)
val SurfaceContainerHighest = Color(0xFF262626)
val SurfaceBright = Color(0xFF2A2A2A)

val TextPrimary = Color(0xFFF2F2F2)
val TextSecondary = Color(0xFFA3A3A3)
val Outline = Color(0xFF6B6B6B)
val OutlineVariant = Color(0xFF2E2E2E)

/** The accent: filled containers (LIVE badge, selected LIVE chip, buttons) with white content. */
val Red = Color(0xFFE2012D)
val OnRed = Color(0xFFFFFFFF)

/** Tinted container for selected chips and similar, with [OnRedContainer] content. */
val RedContainer = Color(0xFF4A0D18)
val OnRedContainer = Color(0xFFFFE1E5)

/** Lighter red for accent text and icons on dark surfaces (links, text buttons, active tab). */
val RedText = Color(0xFFFF4D67)
val ErrorRed = Color(0xFFFF6B7A)

/** A won series in a team's recent form; losses use the error color. */
val WinGreen = Color(0xFF3DDC84)

/** The filled part of a player's health bar in a live game. */
val HealthGreen = Color(0xFF3DDC84)

/** The two sides of a game, as the game itself names and colors them. */
val BlueSide = Color(0xFF2F80ED)
val RedSide = Color(0xFFE5484D)

/** Label colors of the dragons a team took, one per type; an unknown type uses the secondary text color. */
val DragonInfernal = Color(0xFFFF7043)
val DragonOcean = Color(0xFF4FC3F7)
val DragonCloud = Color(0xFFCFD8DC)
val DragonMountain = Color(0xFFBC9A82)
val DragonHextech = Color(0xFF9FA8FF)
val DragonChemtech = Color(0xFF9CCC65)
val DragonElder = Color(0xFFFFD54F)
