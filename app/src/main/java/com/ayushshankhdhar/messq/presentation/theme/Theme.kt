package com.ayushshankhdhar.messq.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.view.WindowCompat
import com.ayushshankhdhar.messq.domain.model.ThemeMode

val Primary = Color(0xFF16A36A)
val PrimaryDark = Color(0xFF0D754B)
val Secondary = Color(0xFFF59E0B)
val StatusGreen = Color(0xFF16A36A)
val StatusAmber = Color(0xFFF59E0B)
val StatusRed = Color(0xFFDC2626)

private val Light = lightColorScheme(
    primary = Primary, onPrimary = Color.White, primaryContainer = Color(0xFFDDF5EA), onPrimaryContainer = PrimaryDark,
    secondary = Secondary, onSecondary = Color(0xFF2B1B00), secondaryContainer = Color(0xFFFFEFD0),
    background = Color(0xFFF7F9F7), onBackground = Color(0xFF18251E),
    surface = Color.White, onSurface = Color(0xFF18251E), surfaceVariant = Color(0xFFEAF0EC), onSurfaceVariant = Color(0xFF718078),
    outline = Color(0xFFCBD5CE), error = StatusRed
)
private val Dark = darkColorScheme(
    primary = Color(0xFF3CCB90), onPrimary = Color(0xFF00281A), primaryContainer = Color(0xFF0D4F36), onPrimaryContainer = Color(0xFFBFF0DA),
    secondary = Secondary, onSecondary = Color(0xFF2B1B00), secondaryContainer = Color(0xFF4A3300),
    background = Color(0xFF101714), onBackground = Color(0xFFF3F7F4),
    surface = Color(0xFF19231D), onSurface = Color(0xFFF3F7F4), surfaceVariant = Color(0xFF24312A), onSurfaceVariant = Color(0xFFA6B3AA),
    outline = Color(0xFF3A4A41), error = Color(0xFFF87171)
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
)
private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp)
)

@Composable
fun MessQTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppTypography, shapes = AppShapes, content = content)
}
