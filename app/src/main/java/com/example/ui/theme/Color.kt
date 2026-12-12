package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian & Charcoal Palette
val ObsidianBlack = Color(0xFF07080A)
val CharcoalSurface = Color(0xFF101216)
val GraphiteCard = Color(0xFF171A21)
val ElevatedGraphite = Color(0xFF1E222B)
val HairlineBorder = Color(0xFF272C37)

val PlatinumText = Color(0xFFF3F5F8)
val PewterSecondary = Color(0xFF9AA3B2)
val SlateMuted = Color(0xFF6B7484)

// Light Mode Palette (Alabaster & Onyx)
val AlabasterBackground = Color(0xFFF5F6F8)
val CrispWhiteSurface = Color(0xFFFFFFFF)
val SoftSlateCard = Color(0xFFECEEF2)
val LightBorder = Color(0xFFD6DBE3)
val OnyxText = Color(0xFF0E1117)
val CharcoalSubtext = Color(0xFF525A68)

// Accent Presets
val ChampagneGold = Color(0xFFD4AF37)
val ChampagneGoldLight = Color(0xFF9E7B12)
val ChampagneGoldContainer = Color(0xFF2D2612)

val PlatinumCyan = Color(0xFF38BDF8)
val PlatinumCyanDark = Color(0xFF0284C7)
val PlatinumCyanContainer = Color(0xFF0E2938)

val EmeraldAccent = Color(0xFF2FD388)
val EmeraldAccentDark = Color(0xFF059669)
val EmeraldContainer = Color(0xFF0F2D21)

val CrimsonVelvet = Color(0xFFF05252)
val CrimsonVelvetDark = Color(0xFFDC2626)
val CrimsonContainer = Color(0xFF341518)

// Semantic Status Tokens
val SentinelEmerald = Color(0xFF2FD388)
val SentinelAmber = Color(0xFFF59E0B)
val SentinelCrimson = Color(0xFFF05252)
val SentinelSapphire = Color(0xFF4C8DFF)

enum class ThemeModePreference(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System Default")
}

enum class AccentColorPreference(
    val label: String,
    val darkPrimary: Color,
    val lightPrimary: Color,
    val darkContainer: Color,
    val hexCode: String
) {
    GOLD("Champagne Gold", ChampagneGold, ChampagneGoldLight, ChampagneGoldContainer, "#D4AF37"),
    CYAN("Platinum Cyan", PlatinumCyan, PlatinumCyanDark, PlatinumCyanContainer, "#38BDF8"),
    EMERALD("Sentinel Emerald", EmeraldAccent, EmeraldAccentDark, EmeraldContainer, "#2FD388"),
    CRIMSON("Velvet Crimson", CrimsonVelvet, CrimsonVelvetDark, CrimsonContainer, "#F05252")
}

enum class FontScalePreference(val label: String, val multiplier: Float) {
    COMPACT("Compact", 0.92f),
    STANDARD("Standard", 1.0f),
    LARGE("Comfortable", 1.1f)
}
