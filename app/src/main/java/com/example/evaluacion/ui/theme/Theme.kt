package com.example.evaluacion.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = AzulClaro,
    onPrimary = Color(0xFF003544),
    primaryContainer = Color(0xFF124B60),
    onPrimaryContainer = Color(0xFFBAE9F5),
    secondary = VerdeClaro,
    onSecondary = Color(0xFF003735),
    secondaryContainer = Color(0xFF224C49),
    onSecondaryContainer = Color(0xFFBAEAE4),
    tertiary = AmbarClaro,
    onTertiary = Color(0xFF422C05),
    tertiaryContainer = Color(0xFF593F15),
    onTertiaryContainer = Color(0xFFFFDDAA),
    background = Color(0xFF101A20),
    onBackground = Color(0xFFE0EAF0),
    surface = Color(0xFF101A20),
    onSurface = Color(0xFFE0EAF0),
    surfaceVariant = Color(0xFF35464D),
    onSurfaceVariant = Color(0xFFBFCDD3),
    surfaceContainer = Color(0xFF1C2931),
    surfaceContainerHigh = Color(0xFF24333C),
    surfaceContainerHighest = Color(0xFF2D3D46),
    outline = Color(0xFF889CA6)
)

private val LightColorScheme = lightColorScheme(
    primary = AzulPetroleo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC5EAF4),
    onPrimaryContainer = Color(0xFF073747),
    secondary = VerdePetroleo,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5EDE8),
    onSecondaryContainer = Color(0xFF163E3B),
    tertiary = Ocre,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8C3),
    onTertiaryContainer = Color(0xFF503710),
    background = Color(0xFFF5F9FB),
    onBackground = Color(0xFF162A35),
    surface = Color(0xFFF5F9FB),
    onSurface = Color(0xFF162A35),
    surfaceVariant = Color(0xFFE1ECF1),
    onSurfaceVariant = Color(0xFF43555E),
    surfaceContainer = Color(0xFFEAF2F5),
    surfaceContainerHigh = Color(0xFFE3EDF1),
    surfaceContainerHighest = Color(0xFFDBE8EE),
    outline = Color(0xFF657B85)
)

@Composable
fun EvaluacionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
