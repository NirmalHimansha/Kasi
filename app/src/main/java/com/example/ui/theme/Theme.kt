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
import com.example.domain.model.ThemeMode

@Immutable
data class KasiSemanticColors(
    val income: Color,
    val expense: Color,
    val goal: Color
)

val LocalKasiColors = staticCompositionLocalOf {
    KasiSemanticColors(
        income = SageIncomeDark,
        expense = CoralExpenseDark,
        goal = TealGoalDark
    )
}

private val KasiDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = AmberOnPrimary,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberOnContainer,
    secondary = CharcoalInk,
    onSecondary = CharcoalBackground,
    secondaryContainer = CharcoalSurfaceContainerHigh,
    onSecondaryContainer = CharcoalInk,
    tertiary = TealGoalDark,
    onTertiary = CharcoalBackground,
    background = CharcoalBackground,
    onBackground = CharcoalInk,
    surface = CharcoalSurface,
    onSurface = CharcoalInk,
    surfaceVariant = CharcoalSurfaceContainer,
    onSurfaceVariant = CharcoalInkMuted,
    surfaceContainerLowest = CharcoalBackground,
    surfaceContainerLow = CharcoalSurfaceContainerLow,
    surfaceContainer = CharcoalSurfaceContainer,
    surfaceContainerHigh = CharcoalSurfaceContainerHigh,
    surfaceContainerHighest = CharcoalSurfaceContainerHighest,
    outline = CharcoalOutline,
    outlineVariant = CharcoalOutlineVariant,
    error = CoralExpenseDark,
    onError = Color(0xFF2B0808)
)

private val KasiLightColorScheme = lightColorScheme(
    primary = DeepAmberPrimary,
    onPrimary = DeepAmberOnPrimary,
    primaryContainer = DeepAmberContainer,
    onPrimaryContainer = DeepAmberOnContainer,
    secondary = LightInk,
    onSecondary = AlabasterSurface,
    secondaryContainer = AlabasterSurfaceContainer,
    onSecondaryContainer = LightInk,
    tertiary = TealGoalLight,
    onTertiary = AlabasterSurface,
    background = AlabasterBackground,
    onBackground = LightInk,
    surface = AlabasterSurface,
    onSurface = LightInk,
    surfaceVariant = AlabasterSurfaceContainer,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = AlabasterSurface,
    surfaceContainerLow = AlabasterSurfaceContainerLow,
    surfaceContainer = AlabasterSurfaceContainer,
    surfaceContainerHigh = AlabasterSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFDCD8CF),
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutlineVariant,
    error = CrimsonExpenseLight,
    onError = Color.White
)

private val KasiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KasiTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (useDark) KasiDarkColorScheme else KasiLightColorScheme
    val semanticColors = if (useDark) {
        KasiSemanticColors(
            income = SageIncomeDark,
            expense = CoralExpenseDark,
            goal = TealGoalDark
        )
    } else {
        KasiSemanticColors(
            income = ForestIncomeLight,
            expense = CrimsonExpenseLight,
            goal = TealGoalLight
        )
    }

    CompositionLocalProvider(LocalKasiColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KasiTypography,
            shapes = KasiShapes,
            content = content
        )
    }
}
