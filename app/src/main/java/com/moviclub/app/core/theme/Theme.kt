package com.moviclub.app.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val MoviClubColorScheme = lightColorScheme(
    primary = DeepGraphite,
    onPrimary = PureWhite,
    secondary = CompetitionOrange,
    onSecondary = PureWhite,
    secondaryContainer = SoftPeach,
    onSecondaryContainer = BurntOrange,
    background = OffWhite,
    onBackground = DeepGraphite,
    surface = PureWhite,
    onSurface = DeepGraphite,
    surfaceVariant = IceGray,
    onSurfaceVariant = Slate,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = OffWhite,
    surfaceContainer = IceGray,
    surfaceContainerHigh = PureWhite,
    surfaceContainerHighest = IceGray,
    outline = BorderGray,
    error = ActionRed
)

private val MoviClubDarkColorScheme = darkColorScheme(
    primary = OffWhiteText,
    onPrimary = MidnightBg,
    secondary = CompetitionOrange,
    onSecondary = PureWhite,
    secondaryContainer = DarkOrangeContainer,
    onSecondaryContainer = SoftOrangeAccent,
    background = MidnightBg,
    onBackground = OffWhiteText,
    surface = DarkCard,
    onSurface = OffWhiteText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = CoolSlate,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightBg,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkBorder,
    error = DarkActionRed
)

private val MoviClubTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.0).sp
        ),
        headlineLarge = base.headlineLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp
        ),
        headlineMedium = base.headlineMedium.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp
        ),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    )
}

/** Cores semânticas que não existem no ColorScheme do Material 3. */
@Immutable
data class MoviClubExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val heroSurface: Color,
    val onHeroSurface: Color,
    val heroBorder: Color
)

/**
 * Estilos de telemetria (números dinâmicos). Usam fonte monoespaçada com numerais tabulares ("tnum").
 * TODO: trocar FontFamily.Monospace por JetBrains Mono quando a fonte for adicionada em res/font.
 */
@Immutable
data class MoviClubTelemetryTypography(
    val large: TextStyle,
    val medium: TextStyle,
    val small: TextStyle
)

private val TelemetryFontFamily = FontFamily.Monospace

private val MoviClubTelemetry = MoviClubTelemetryTypography(
    large = TextStyle(
        fontFamily = TelemetryFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        fontFeatureSettings = "tnum"
    ),
    medium = TextStyle(
        fontFamily = TelemetryFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        fontFeatureSettings = "tnum"
    ),
    small = TextStyle(
        fontFamily = TelemetryFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        fontFeatureSettings = "tnum"
    )
)

private val LightMoviClubColors = MoviClubExtendedColors(
    success = ConsistencyGreen,
    successContainer = SoftMint,
    warning = LeagueAmber,
    warningContainer = SoftAmber,
    heroSurface = LightHeroSurface,
    onHeroSurface = LightOnHeroSurface,
    heroBorder = LightHeroBorder
)

private val DarkMoviClubColors = MoviClubExtendedColors(
    success = DarkSuccessGreen,
    successContainer = DarkSuccessContainer,
    warning = DarkLeagueAmber,
    warningContainer = DarkAmberContainer,
    heroSurface = DarkHeroSurface,
    onHeroSurface = DarkOnHeroSurface,
    heroBorder = DarkHeroBorder
)

private val LocalMoviClubColors = staticCompositionLocalOf { LightMoviClubColors }

private val LocalMoviClubTelemetry = staticCompositionLocalOf { MoviClubTelemetry }

/** Acesso aos tokens próprios do MoviClub: `MoviClubTheme.colors.success`, `MoviClubTheme.telemetry.large`. */
object MoviClubTheme {
    val colors: MoviClubExtendedColors
        @Composable @ReadOnlyComposable get() = LocalMoviClubColors.current

    val telemetry: MoviClubTelemetryTypography
        @Composable @ReadOnlyComposable get() = LocalMoviClubTelemetry.current
}

/**
 * Tema raiz do MoviClub baseado em Material 3 com extensão de cores semânticas ([MoviClubExtendedColors])
 * e estilos de telemetria tabular ([MoviClubTelemetryTypography]).
 */
@Composable
fun MoviClubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MoviClubDarkColorScheme else MoviClubColorScheme
    val extendedColors = if (darkTheme) DarkMoviClubColors else LightMoviClubColors

    CompositionLocalProvider(
        LocalMoviClubColors provides extendedColors,
        LocalMoviClubTelemetry provides MoviClubTelemetry
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MoviClubTypography,
            content = content
        )
    }
}
