package com.pixdroid.app.core.designsystem

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.pixdroid.app.R
import com.pixdroid.app.core.model.AnimationIntensity
import com.pixdroid.app.core.model.AppSettings
import com.pixdroid.app.core.model.Density
import com.pixdroid.app.core.model.ThemeMode

// ---------------------------------------------------------------------------
// Brand palette — lavender / violet with a warm mauve accent.
// ---------------------------------------------------------------------------

object PixColors {
    val Violet = Color(0xFF5B3FD1)
    val VioletDeep = Color(0xFF2E1B70)
    val Lavender = Color(0xFFC9B8FF)
    val Lilac = Color(0xFFEDE5FF)
    val Mauve = Color(0xFF9A5C85)
    val Ink = Color(0xFF17131F)
    val Paper = Color(0xFFFCFAFF)
    val Amoled = Color(0xFF000000)
    val Spring = Color(0xFFB8FFDA)
}

val GeomFamily = FontFamily(
    Font(R.font.geom, FontWeight.Normal),
    Font(R.font.geom, FontWeight.Medium),
    Font(R.font.geom, FontWeight.SemiBold),
    Font(R.font.geom, FontWeight.Bold)
)

val PixTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = GeomFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 58.sp, lineHeight = 58.sp, letterSpacing = (-1.8).sp
    ),
    displayMedium = TextStyle(
        fontFamily = GeomFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 46.sp, lineHeight = 48.sp, letterSpacing = (-1.2).sp
    ),
    displaySmall = TextStyle(
        fontFamily = GeomFamily, fontWeight = FontWeight.Medium,
        fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = GeomFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 31.sp, lineHeight = 35.sp, letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = GeomFamily, fontWeight = FontWeight.Medium,
        fontSize = 26.sp, lineHeight = 31.sp, letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = GeomFamily, fontWeight = FontWeight.Medium,
        fontSize = 22.sp, lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 14.sp, lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp, lineHeight = 18.sp, letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.5.sp
    )
)

private fun schemeFor(accent: Color, dark: Boolean, amoled: Boolean): ColorScheme {
    val base = if (dark) {
        darkColorScheme(
            primary = accent.lighten(0.45f),
            onPrimary = Color(0xFF23105C),
            primaryContainer = accent.darken(0.28f),
            onPrimaryContainer = Color(0xFFE9E1FF),
            secondary = Color(0xFFCFC2EA),
            onSecondary = Color(0xFF362B4D),
            secondaryContainer = Color(0xFF4B3E68),
            onSecondaryContainer = Color(0xFFE9DFFF),
            tertiary = Color(0xFFF0B7D9),
            onTertiary = Color(0xFF4B1D38),
            tertiaryContainer = Color(0xFF673A54),
            onTertiaryContainer = Color(0xFFFFD8EC),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            background = if (amoled) PixColors.Amoled else Color(0xFF100D18),
            onBackground = Color(0xFFE8E0F2),
            surface = if (amoled) PixColors.Amoled else Color(0xFF100D18),
            onSurface = Color(0xFFE8E0F2),
            surfaceVariant = Color(0xFF49454F),
            onSurfaceVariant = Color(0xFFCAC4D0),
            outline = Color(0xFF938F99),
            outlineVariant = Color(0xFF3A3542)
        )
    } else {
        lightColorScheme(
            primary = accent.darken(0.05f),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE7DEFF),
            onPrimaryContainer = Color(0xFF1E0A55),
            secondary = Color(0xFF6A5C8B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFEDE4FF),
            onSecondaryContainer = Color(0xFF251A44),
            tertiary = Color(0xFF8B4C74),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFD8EC),
            onTertiaryContainer = Color(0xFF3A0B27),
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
            background = Color(0xFFFCFAFF),
            onBackground = Color(0xFF1C1B22),
            surface = Color(0xFFFCFAFF),
            onSurface = Color(0xFF1C1B22),
            surfaceVariant = Color(0xFFE7E0EE),
            onSurfaceVariant = Color(0xFF49454E),
            outline = Color(0xFF7A757F),
            outlineVariant = Color(0xFFCBC4CF)
        )
    }
    return base.copy(
        surfaceContainerLowest = if (dark) (if (amoled) Color(0xFF000000) else Color(0xFF0C0912)) else Color(0xFFFFFFFF),
        surfaceContainerLow = if (dark) (if (amoled) Color(0xFF060409) else Color(0xFF17131F)) else Color(0xFFF7F3FC),
        surfaceContainer = if (dark) (if (amoled) Color(0xFF0A0710) else Color(0xFF1C1725)) else Color(0xFFF2EDF9),
        surfaceContainerHigh = if (dark) (if (amoled) Color(0xFF100B18) else Color(0xFF241E2F)) else Color(0xFFECE5F5),
        surfaceContainerHighest = if (dark) (if (amoled) Color(0xFF171020) else Color(0xFF2C2538)) else Color(0xFFE6DFEF),
        surfaceDim = if (dark) Color(0xFF0B0811) else Color(0xFFDED7E7),
        surfaceBright = if (dark) Color(0xFF342D40) else Color(0xFFFCFAFF)
    )
}

private fun Color.darken(factor: Float): Color = Color(
    red = (red * (1f - factor)).coerceIn(0f, 1f),
    green = (green * (1f - factor)).coerceIn(0f, 1f),
    blue = (blue * (1f - factor)).coerceIn(0f, 1f),
    alpha = alpha
)

private fun Color.lighten(factor: Float): Color = Color(
    red = (red + (1f - red) * factor).coerceIn(0f, 1f),
    green = (green + (1f - green) * factor).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * factor).coerceIn(0f, 1f),
    alpha = alpha
)

// ---------------------------------------------------------------------------
// Composition locals
// ---------------------------------------------------------------------------

data class PixMotion(val scale: Float)

val LocalPixMotion = staticCompositionLocalOf { PixMotion(1f) }
val LocalPixDensity = staticCompositionLocalOf { Density.DEFAULT }
val LocalPixSettings = staticCompositionLocalOf { AppSettings.DEFAULTS }

object PixSpacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 44.dp
    val screen = 20.dp
}

@Composable
fun PixdroidTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val dark = when (settings.appearance.theme) {
        ThemeMode.LIGHT.name -> false
        ThemeMode.DARK.name, ThemeMode.AMOLED.name -> true
        else -> isSystemInDarkTheme()
    }
    val amoled = settings.appearance.theme == ThemeMode.AMOLED.name
    val context = LocalContext.current
    val accent = Color(settings.appearance.accentArgb)
    val dynamic = settings.appearance.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scheme = when {
        dynamic && dark && !amoled -> dynamicDarkColorScheme(context)
        dynamic && dark && amoled -> dynamicDarkColorScheme(context).let { d ->
            d.copy(background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF07060A), surfaceContainer = Color(0xFF0D0B12))
        }
        dynamic -> dynamicLightColorScheme(context)
        else -> schemeFor(accent, dark, amoled)
    }
    val fontScale = settings.appearance.fontScale.coerceIn(0.85f, 1.3f)
    val typography = PixTypography.scaled(fontScale)
    val motion = when {
        settings.appearance.reducedMotion -> 0f
        settings.appearance.animationIntensity == AnimationIntensity.NONE.name -> 0f
        settings.appearance.animationIntensity == AnimationIntensity.REDUCED.name -> 0.45f
        else -> 1f
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(
        LocalPixMotion provides PixMotion(motion),
        LocalPixDensity provides when (settings.appearance.density) {
            Density.COMPACT.name -> Density.COMPACT
            Density.COMFORTABLE.name -> Density.COMFORTABLE
            else -> Density.DEFAULT
        },
        LocalPixSettings provides settings
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = if (motion == 0f) MotionScheme.standard() else MotionScheme.expressive(),
            typography = typography,
            shapes = androidx.compose.material3.Shapes(
                extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
            ),
            content = { androidx.compose.material3.Surface(color = scheme.surface, contentColor = scheme.onSurface, modifier = androidx.compose.ui.Modifier.fillMaxSize()) { content() } }
        )
    }
}

private fun Typography.scaled(scale: Float): Typography {
    fun TextStyle.s(): TextStyle = copy(
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale
    )
    return Typography(
        displayLarge = displayLarge.s(), displayMedium = displayMedium.s(),
        displaySmall = displaySmall.s(), headlineLarge = headlineLarge.s(),
        headlineMedium = headlineMedium.s(), headlineSmall = headlineSmall.s(),
        titleLarge = titleLarge.s(), titleMedium = titleMedium.s(),
        titleSmall = titleSmall.s(), bodyLarge = bodyLarge.s(),
        bodyMedium = bodyMedium.s(), bodySmall = bodySmall.s(),
        labelLarge = labelLarge.s(), labelMedium = labelMedium.s(),
        labelSmall = labelSmall.s()
    )
}

/** Density-aware vertical rhythm for lists. */
@Composable
fun pixGap(): androidx.compose.ui.unit.Dp = when (LocalPixDensity.current) {
    Density.COMPACT -> 10.dp
    Density.COMFORTABLE -> 20.dp
    else -> 14.dp
}

