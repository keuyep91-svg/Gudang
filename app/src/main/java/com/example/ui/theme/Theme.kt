package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GudangSemanticColors(
    val brandGradientStart: Color,
    val brandGradientEnd: Color,
    val reportGradientStart: Color,
    val reportGradientEnd: Color,
    val income: Color,
    val incomeContainer: Color,
    val onIncome: Color,
    val expense: Color,
    val expenseContainer: Color,
    val onExpense: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val profitHighlight: Color,
    val omzetHighlight: Color,
    val cardBorder: Color,
    val subtleSurface: Color
)

private val LightSemanticColors = GudangSemanticColors(
    brandGradientStart = BrightBlue,
    brandGradientEnd = IndigoAccent,
    reportGradientStart = Slate800,
    reportGradientEnd = Slate900,
    income = Emerald600,
    incomeContainer = Emerald50,
    onIncome = Color.White,
    expense = Rose600,
    expenseContainer = Rose50,
    onExpense = Color.White,
    warning = Amber600,
    warningContainer = Amber100,
    onWarningContainer = Amber600,
    profitHighlight = Amber400,
    omzetHighlight = Emerald400,
    cardBorder = Slate200,
    subtleSurface = Slate50
)

private val DarkSemanticColors = GudangSemanticColors(
    brandGradientStart = CobaltBlue,
    brandGradientEnd = IndigoAccent,
    reportGradientStart = Slate800,
    reportGradientEnd = Slate950,
    income = Emerald400,
    incomeContainer = Color(0xFF064E3B),
    onIncome = Slate950,
    expense = Color(0xFFFB7185),
    expenseContainer = Color(0xFF4C0519),
    onExpense = Slate950,
    warning = Amber400,
    warningContainer = Color(0xFF451A03),
    onWarningContainer = Amber400,
    profitHighlight = Amber400,
    omzetHighlight = Emerald400,
    cardBorder = Slate700,
    subtleSurface = Slate800
)

val LocalGudangColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = BrightBlue,
    onPrimary = Color.White,
    primaryContainer = SkyBlueSoft,
    onPrimaryContainer = CobaltBlue,
    secondary = IndigoAccent,
    onSecondary = Color.White,
    secondaryContainer = SkyBlueTint,
    onSecondaryContainer = IndigoAccent,
    tertiary = Emerald600,
    onTertiary = Color.White,
    background = Slate100,
    onBackground = Slate800,
    surface = Color.White,
    onSurface = Slate800,
    surfaceVariant = Slate50,
    onSurfaceVariant = Slate500,
    outline = Slate200,
    error = Rose600,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltLight,
    onPrimary = Slate950,
    primaryContainer = CobaltBlue,
    onPrimaryContainer = SkyBlueSoft,
    secondary = CobaltLight,
    onSecondary = Slate950,
    secondaryContainer = Slate800,
    onSecondaryContainer = SkyBlueSoft,
    tertiary = Emerald400,
    onTertiary = Slate950,
    background = Slate950,
    onBackground = Slate100,
    surface = Slate900,
    onSurface = Slate100,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    outline = Slate700,
    error = Color(0xFFFB7185),
    onError = Slate950
)

@Composable
fun GudangKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalGudangColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GudangTypography,
            content = content
        )
    }
}
