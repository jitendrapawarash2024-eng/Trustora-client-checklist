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
import com.example.data.model.EmployeeRating
import com.example.data.model.OrderStatus

@Immutable
data class StatusPalette(
    val color: Color,
    val container: Color,
    val onContainer: Color
)

@Immutable
data class TrustoraSemanticColors(
    val now: StatusPalette,
    val complete: StatusPalette,
    val cancelled: StatusPalette,
    val uncomplete: StatusPalette,
    val warning: StatusPalette,
    val border: Color,
    val isDark: Boolean
) {
    fun forStatus(status: OrderStatus): StatusPalette = when (status) {
        OrderStatus.NOW -> now
        OrderStatus.COMPLETE -> complete
        OrderStatus.CANCELLED -> cancelled
        OrderStatus.UNCOMPLETE -> uncomplete
    }

    fun forRating(rating: EmployeeRating): Color = when (rating) {
        EmployeeRating.BAD -> if (isDark) StatusCancelledDark else RatingBadColor
        EmployeeRating.NORMAL -> if (isDark) Color(0xFF90A4AE) else RatingNormalColor
        EmployeeRating.GOOD -> if (isDark) StatusNowDark else RatingGoodColor
        EmployeeRating.BETTER -> if (isDark) Color(0xFF4DB6AC) else RatingBetterColor
        EmployeeRating.BEST -> if (isDark) StatusCompleteDark else RatingBestColor
    }
}

private val LightSemanticColors = TrustoraSemanticColors(
    now = StatusPalette(StatusNowBlue, StatusNowContainerLight, StatusNowBlue),
    complete = StatusPalette(StatusCompleteGreen, StatusCompleteContainerLight, StatusCompleteGreen),
    cancelled = StatusPalette(StatusCancelledRed, StatusCancelledContainerLight, StatusCancelledRed),
    uncomplete = StatusPalette(StatusUncompleteDarkRed, StatusUncompleteContainerLight, StatusUncompleteDarkRed),
    warning = StatusPalette(WarningAmber, WarningAmberContainerLight, WarningAmber),
    border = LightBorder,
    isDark = false
)

private val DarkSemanticColors = TrustoraSemanticColors(
    now = StatusPalette(StatusNowDark, StatusNowContainerDark, StatusNowDark),
    complete = StatusPalette(StatusCompleteDark, StatusCompleteContainerDark, StatusCompleteDark),
    cancelled = StatusPalette(StatusCancelledDark, StatusCancelledContainerDark, StatusCancelledDark),
    uncomplete = StatusPalette(StatusUncompleteDark, StatusUncompleteContainerDark, StatusUncompleteDark),
    warning = StatusPalette(Color(0xFFFBBF24), WarningAmberContainerDark, Color(0xFFFDE68A)),
    border = DarkBorder,
    isDark = true
)

val LocalTrustoraColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = TrustoraNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7F7),
    onPrimaryContainer = TrustoraNavyDark,
    secondary = TrustoraSkyDark,
    onSecondary = Color.White,
    secondaryContainer = StatusNowContainerLight,
    onSecondaryContainer = StatusNowBlue,
    tertiary = StatusCompleteGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightBorder,
    outlineVariant = Color(0xFFE4E9F2),
    error = StatusCancelledRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = TrustoraSky,
    onPrimary = TrustoraNavyDark,
    primaryContainer = TrustoraNavyLight,
    onPrimaryContainer = Color.White,
    secondary = StatusNowDark,
    onSecondary = Color(0xFF0A1F38),
    secondaryContainer = StatusNowContainerDark,
    onSecondaryContainer = StatusNowDark,
    tertiary = StatusCompleteDark,
    onTertiary = Color(0xFF0B2611),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkBorder,
    outlineVariant = Color(0xFF232F44),
    error = StatusCancelledDark,
    onError = Color(0xFF3E0F0F)
)

val TrustoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun TrustoraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantics = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalTrustoraColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = TrustoraShapes,
            content = content
        )
    }
}
