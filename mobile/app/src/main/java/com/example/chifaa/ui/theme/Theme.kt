package com.example.chifaa.ui.theme

import androidx.compose.ui.graphics.Color
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val Rose = lightColorScheme(
    primary = Color(0xFF942D57), onPrimary = Color.White,
    primaryContainer = Color(0xFFFBDDE8), onPrimaryContainer = Color(0xFF49192C),
    secondary = Color(0xFF795061), secondaryContainer = Color(0xFFF7DFE7),
    onSecondaryContainer = Color(0xFF4C2437), surface = Color.White,
    background = Color(0xFFFFF6F8), surfaceVariant = Color(0xFFF8EDF1),
    surfaceContainerHighest = Color(0xFFFFFFFF), onSurface = Color(0xFF332430),
    onBackground = Color(0xFF332430), outline = Color(0xFF886974)
)
@Composable
fun CHIFAATheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Rose,typography = Typography,content = content)
}
