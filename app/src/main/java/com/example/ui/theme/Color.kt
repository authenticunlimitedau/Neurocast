package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Futuristic Obsidian & Deep Slate Surfaces (Linear / Raycast / VisionOS Dark-Mode)
val OledBlack = Color(0xFF030508)
val SurfaceObsidian = Color(0xFF070A11)
val SurfaceSlate = Color(0xFF0D131F)
val SurfaceCard = Color(0xFF121927)
val SurfaceCardElevated = Color(0xFF172033)

// Backward-compatible surface aliases for existing screens
val SurfaceContainer = SurfaceSlate
val SurfaceContainerHigh = SurfaceCard

// Translucent Glass Surfaces & Hairline Borders (1px white/10 aesthetics)
val GlassSurface = Color(0xCC070A11)
val GlassCard = Color(0xAA0D131F)
val GlassCardHighlight = Color(0x1AFFFFFF)
val BorderGlass = Color(0x1FFFFFFF) // ~12% white subtle glass hairline
val BorderGlassActive = Color(0x3D00F2FE) // Subtle cyan tint border on active focus
val BorderHairline = Color(0xFF1E293B)
val BorderSubtle = Color(0xFF26344B)

// Brand Core Accents & Glow Highlights
val NeonCyan = Color(0xFF00F2FE)
val NeonCyanDim = Color(0xFF003840)
val NeonCyanContainer = Color(0xFF03242A)
val NeonCyanGlow = Color(0x4000F2FE)

val ElectricViolet = Color(0xFF8B5CF6)
val ElectricVioletDim = Color(0xFF2E1A54)
val ElectricVioletContainer = Color(0xFF180D2E)
val ElectricVioletGlow = Color(0x408B5CF6)

// Universal Cast & Mesh Network Accents (Roku / Google Cast / Samsung / Windows)
val CastSkyBlue = Color(0xFF38BDF8)
val CastSkyBlueContainer = Color(0xFF072738)
val CastSkyBlueGlow = Color(0x4038BDF8)

// Status & Telemetry Indicators
val StatusOnline = Color(0xFF10B981)
val StatusOnlineBg = Color(0xFF04291B)
val StatusOnlineGlow = Color(0x4010B981)

val StatusRateLimited = Color(0xFFF59E0B)
val StatusWarning = StatusRateLimited
val StatusRateLimitedBg = Color(0xFF291802)

val StatusError = Color(0xFFF43F5E)
val StatusErrorBg = Color(0xFF2E0911)

val StatusIdle = Color(0xFF64748B)
val StatusIdleBg = Color(0xFF0F172A)

// Typography Palette
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

// Syntax / Code Surface
val CodeBlockBg = Color(0xFF05070B)
val CodeKeyword = Color(0xFFC084FC)
val CodeString = Color(0xFF34D399)
val CodeComment = Color(0xFF64748B)
val CodeNumber = Color(0xFF38BDF8)
val CodeType = Color(0xFFFBBF24)
