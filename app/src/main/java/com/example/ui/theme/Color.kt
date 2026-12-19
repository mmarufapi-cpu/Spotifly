package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object SpotiflyThemeState {
    var isDark by mutableStateOf(false)
}

val SpotiflyBackground: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF0E0E10) else Color(0xFFFFFFFF)

val SpotiflyElevated: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF1A1A1E) else Color(0xFFFFFFFF)

val SpotiflyInk: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFF3F3F5) else Color(0xFF161616)

val SpotiflyOnInk: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF121214) else Color(0xFFFFFFFF)

val SpotiflyAccent: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFF3F3F5) else Color(0xFF161616)

val SpotiflyAccentDark: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFE0E0E4) else Color(0xFF161616)

val SpotiflySurface: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF1C1C21) else Color(0xFFF4F4F4)

val SpotiflySurfaceAlt: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF18181C) else Color(0xFFF5F5F5)

val SpotiflyFieldBg: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF222228) else Color(0xFFF0F0F0)

val SpotiflyPillBg: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF2A2A32) else Color(0xFFEDEDED)

val SpotiflyDivider: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF26262C) else Color(0xFFEBEBEB)

val SpotiflyCardBorder: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF2E2E36) else Color(0xFFE2E2E2)

val SpotiflySettingsDivider: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF292930) else Color(0xFFE4E4E4)

val SpotiflyProgressTrack: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF2C2C34) else Color(0xFFE9E9E9)

val SpotiflyGrey: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFA0A0AA) else Color(0xFF666666)

val SpotiflyGreyDark: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFB4B4BE) else Color(0xFF5C5C5C)

val SpotiflyGreyBody: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFC8C8D0) else Color(0xFF454545)

val SpotiflyGreySubtle: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF888894) else Color(0xFF8A8A8A)

val SpotiflySwitchOff: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF3E3E48) else Color(0xFFC4C4C4)

val SpotiflyEveningMixBg: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFF2A1E1D) else Color(0xFFF6E4E1)

val SpotiflyEveningMixSub: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFD0C2C0) else Color(0xFF3D3D3D)

val SpotiflyPlayerSub: Color
    get() = if (SpotiflyThemeState.isDark) Color(0xFFB0B0BA) else Color(0xFF555555)
