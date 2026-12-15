package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AccentPreset(
    val key: String,
    val primaryColor: Color,
    val accentColor: Color,
    val outgoingLight: Color,
    val outgoingDark: Color
) {
    TEAL("teal", TealPrimary, SignalGreenAccent, LightOutgoingBubble, DarkOutgoingBubble),
    EMERALD("emerald", Color(0xFF047857), Color(0xFF10B981), Color(0xFFD1FAE5), Color(0xFF065F46)),
    OCEAN("ocean", Color(0xFF0369A1), Color(0xFF0EA5E9), Color(0xFFE0F2FE), Color(0xFF075985)),
    INDIGO("indigo", Color(0xFF3730A3), Color(0xFF6366F1), Color(0xFFE0E7FF), Color(0xFF312E81)),
    VIOLET("violet", Color(0xFF6D28D9), Color(0xFF8B5CF6), Color(0xFFEDE9FE), Color(0xFF4C1D95)),
    ROSE("rose", Color(0xFFBE123C), Color(0xFFF43F5E), Color(0xFFFFE4E6), Color(0xFF881337)),
    AMBER("amber", Color(0xFFB45309), Color(0xFFF59E0B), Color(0xFFFEF3C7), Color(0xFF78350F));

    companion object {
        fun fromKey(key: String?): AccentPreset = entries.firstOrNull { it.key == key } ?: TEAL
    }
}

enum class FontSizePreset(val key: String, val multiplier: Float) {
    SMALL("small", 0.90f),
    MEDIUM("medium", 1.00f),
    LARGE("large", 1.15f),
    EXTRA_LARGE("extra_large", 1.30f);

    companion object {
        fun fromKey(key: String?): FontSizePreset = entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

@Immutable
data class SaFFAtExtendedColors(
    val isDark: Boolean,
    val topBarContainer: Color,
    val onTopBar: Color,
    val accent: Color,
    val onAccent: Color,
    val chatBg: Color,
    val incomingBubble: Color,
    val outgoingBubble: Color,
    val unreadBadge: Color,
    val readTick: Color,
    val secondaryText: Color,
    val divider: Color,
    val callBg: Color,
    val callSurface: Color,
    val onCall: Color,
    val onCallMuted: Color,
    val callEnd: Color,
    val callAccept: Color,
    val callReconnect: Color
)

val LocalSaFFAtColors = staticCompositionLocalOf {
    SaFFAtExtendedColors(
        isDark = false,
        topBarContainer = TealPrimary,
        onTopBar = Color.White,
        accent = SignalGreenAccent,
        onAccent = LightOnSurface,
        chatBg = LightChatBg,
        incomingBubble = LightIncomingBubble,
        outgoingBubble = LightOutgoingBubble,
        unreadBadge = SignalGreenAccent,
        readTick = Color(0xFF34B7F1),
        secondaryText = LightOnSurfaceVariant,
        divider = LightOutline,
        callBg = CallBgLightMode,
        callSurface = CallSurface,
        onCall = OnCallWhite,
        onCallMuted = OnCallMuted,
        callEnd = CallEndRed,
        callAccept = SignalGreenAccent,
        callReconnect = CallReconnectAmber
    )
}

val SaFFAtShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SaFFAtChAtTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.TEAL,
    fontSizePreset: FontSizePreset = FontSizePreset.MEDIUM,
    useBengali: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = if (accentPreset == AccentPreset.TEAL) SignalGreenDarkAccent else accentPreset.accentColor,
            onPrimary = Color(0xFF081B18),
            primaryContainer = TealPrimaryDarkTopBar,
            onPrimaryContainer = DarkOnSurface,
            secondary = accentPreset.accentColor,
            onSecondary = Color(0xFF081B18),
            secondaryContainer = DarkSurfaceContainer,
            onSecondaryContainer = DarkOnSurface,
            background = DarkSurface,
            onBackground = DarkOnSurface,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceContainer,
            onSurfaceVariant = DarkOnSurfaceVariant,
            surfaceContainer = DarkSurfaceContainer,
            surfaceContainerLow = DarkSurfaceContainerLow,
            outline = DarkOutline,
            error = CallEndDarkRed,
            onError = Color(0xFF410E0B)
        )
    } else {
        lightColorScheme(
            primary = accentPreset.primaryColor,
            onPrimary = Color.White,
            primaryContainer = accentPreset.outgoingLight,
            onPrimaryContainer = LightOnSurface,
            secondary = accentPreset.accentColor,
            onSecondary = LightOnSurface,
            secondaryContainer = LightSurfaceContainer,
            onSecondaryContainer = LightOnSurface,
            background = LightSurface,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceContainerLow,
            onSurfaceVariant = LightOnSurfaceVariant,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerLow = LightSurfaceContainerLow,
            outline = LightOutline,
            error = DestructiveRed,
            onError = Color.White
        )
    }

    val extendedColors = if (isDark) {
        SaFFAtExtendedColors(
            isDark = true,
            topBarContainer = if (accentPreset == AccentPreset.TEAL) TealPrimaryDarkTopBar else DarkSurfaceContainer,
            onTopBar = DarkOnSurface,
            accent = if (accentPreset == AccentPreset.TEAL) SignalGreenDarkAccent else accentPreset.accentColor,
            onAccent = DarkSurface,
            chatBg = DarkChatBg,
            incomingBubble = DarkIncomingBubble,
            outgoingBubble = accentPreset.outgoingDark,
            unreadBadge = if (accentPreset == AccentPreset.TEAL) SignalGreenDarkAccent else accentPreset.accentColor,
            readTick = Color(0xFF53BDEB),
            secondaryText = DarkOnSurfaceVariant,
            divider = DarkOutline,
            callBg = CallBgDarkMode,
            callSurface = CallSurface,
            onCall = OnCallWhite,
            onCallMuted = OnCallMuted,
            callEnd = CallEndRed,
            callAccept = SignalGreenAccent,
            callReconnect = CallReconnectAmber
        )
    } else {
        SaFFAtExtendedColors(
            isDark = false,
            topBarContainer = accentPreset.primaryColor,
            onTopBar = Color.White,
            accent = accentPreset.accentColor,
            onAccent = LightOnSurface,
            chatBg = LightChatBg,
            incomingBubble = LightIncomingBubble,
            outgoingBubble = accentPreset.outgoingLight,
            unreadBadge = accentPreset.accentColor,
            readTick = Color(0xFF34B7F1),
            secondaryText = LightOnSurfaceVariant,
            divider = LightOutline,
            callBg = CallBgLightMode,
            callSurface = CallSurface,
            onCall = OnCallWhite,
            onCallMuted = OnCallMuted,
            callEnd = CallEndRed,
            callAccept = SignalGreenAccent,
            callReconnect = CallReconnectAmber
        )
    }

    val typography = buildSaFFAtTypography(
        scaleMultiplier = fontSizePreset.multiplier,
        useBengali = useBengali
    )

    CompositionLocalProvider(LocalSaFFAtColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = SaFFAtShapes,
            content = content
        )
    }
}
