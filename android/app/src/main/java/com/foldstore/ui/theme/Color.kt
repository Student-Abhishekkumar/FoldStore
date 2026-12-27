package com.foldstore.ui.theme

import androidx.compose.ui.graphics.Color

// Light — "Bold Pop" (warm cream surfaces, ink borders, crimson CTA, category colours)
val RoyalBackground = Color(0xFFFFF6E9)
val RoyalSurface = Color(0xFFFFFFFF)
val RoyalOutline = Color(0xFFEADBC8)
val RoyalOutlineStrong = Color(0xFF1D1235)
val RoyalInk = Color(0xFF1D1235)
val RoyalInk2 = Color(0xFF4B4566)
val RoyalMuted = Color(0xFF8A849E)
val RoyalSurfaceAlt = Color(0xFFF7EEE2)

// Dark — "Midnight Velvet" (deep espresso-black surfaces with luminous red & gold)
val VelvetBackground = Color(0xFF130B0B)
val VelvetSurface = Color(0xFF1E1312)
val VelvetOutline = Color(0xFF3E2823)
val VelvetOutlineStrong = Color(0xFF5A3C34)
val VelvetInk = Color(0xFFFFF4E8)
val VelvetInk2 = Color(0xFFE2C8BB)
val VelvetMuted = Color(0xFFC2A394)
val VelvetSurfaceAlt = Color(0xFF2A1A17)

// Premium Red & Gold Accents
val RoyalRed = Color(0xFFE11D48)
val RoyalRedContainer = Color(0xFFFFE4E6)
val RoyalOnRedContainer = Color(0xFF881337)
val VelvetRed = Color(0xFFFF6B6B)
val VelvetRedContainer = Color(0xFF4A1015)
val VelvetOnRedContainer = Color(0xFFFFD9D6)

val RoyalGold = Color(0xFF8F5E08)
val RoyalGoldAccent = Color(0xFFC99A2E)
val RoyalGoldContainer = Color(0xFFFBEBC8)
val RoyalOnGoldContainer = Color(0xFF4A2E00)
val VelvetGold = Color(0xFFF2C14E)
val VelvetGoldAccent = Color(0xFFD9A441)
val VelvetGoldContainer = Color(0xFF3E2E0E)
val VelvetOnGoldContainer = Color(0xFFFBE7B5)

// Rank / trust colors: gold for verified, crimson for trusted, bronze for fresh
val RankVerifiedLight = Color(0xFF8F5E08)
val RankTrustedLight = Color(0xFFE11D48)
val RankFreshLight = Color(0xFF8A5A2B)
val RankVerifiedDark = Color(0xFFF2C14E)
val RankTrustedDark = Color(0xFFFF6B6B)
val RankFreshDark = Color(0xFFD9A066)

/** Bold Pop category colours: one solid per category, reused on stripes, tiles and chips. */
fun categoryColor(category: String): Color = when (category.lowercase()) {
    "music" -> Color(0xFFEC4899)
    "games" -> Color(0xFFF97316)
    "tools" -> Color(0xFF0EA5E9)
    "privacy" -> Color(0xFF8B5CF6)
    "media" -> Color(0xFFF43F5E)
    "productivity" -> Color(0xFFF59E0B)
    "reading" -> Color(0xFF14B8A6)
    "social" -> Color(0xFF6366F1)
    "dev" -> Color(0xFF0EA5E9)
    "system" -> Color(0xFF64748B)
    "art" -> Color(0xFFDB2777)
    else -> Color(0xFFE11D48)
}

fun categoryContainerColor(category: String): Color = categoryColor(category).copy(alpha = 0.14f)
