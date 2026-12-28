package com.ideasapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ideasapp.domain.model.FolderKind

object IdeasColors {
    val IndigoPrimary = Color(0xFF4F46E5)
    val IndigoLight = Color(0xFF818CF8)
    val IdeasAmber = Color(0xFFD97706)
    val IdeasAmberBg = Color(0xFFFEF3C7)
    val ActionsEmerald = Color(0xFF059669)
    val ActionsEmeraldBg = Color(0xFFD1FAE5)
    val TodosSky = Color(0xFF0284C7)
    val TodosSkyBg = Color(0xFFE0F2FE)
    val LaterViolet = Color(0xFF7C3AED)
    val LaterVioletBg = Color(0xFFEDE9FE)
    val CustomSlate = Color(0xFF475569)
    val CustomSlateBg = Color(0xFFE2E8F0)
    val OverdueRose = Color(0xFFE11D48)
    val OverdueRoseBg = Color(0xFFFFE4E6)

    fun folderTint(kind: FolderKind): Color = when (kind) {
        FolderKind.IDEAS -> IdeasAmber
        FolderKind.ACTIONS -> ActionsEmerald
        FolderKind.TODOS -> TodosSky
        FolderKind.LATER -> LaterViolet
        FolderKind.CUSTOM -> CustomSlate
    }

    fun folderBackground(kind: FolderKind, dark: Boolean): Color = when (kind) {
        FolderKind.IDEAS -> if (dark) Color(0xFF451A03) else IdeasAmberBg
        FolderKind.ACTIONS -> if (dark) Color(0xFF022C22) else ActionsEmeraldBg
        FolderKind.TODOS -> if (dark) Color(0xFF082F49) else TodosSkyBg
        FolderKind.LATER -> if (dark) Color(0xFF2E1065) else LaterVioletBg
        FolderKind.CUSTOM -> if (dark) Color(0xFF1E293B) else CustomSlateBg
    }

    fun parseHexOrDefault(hex: String, fallback: Color = IndigoPrimary): Color =
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF134E4A),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFE11D48),
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519)
)

private val IdeasTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun IdeasappTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = IdeasTypography,
        content = content
    )
}
