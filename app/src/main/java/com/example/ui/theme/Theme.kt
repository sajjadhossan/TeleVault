package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.ui.graphics.vector.ImageVector

private val DarkColorScheme = darkColorScheme(
    primary = VaultPrimary,
    secondary = VaultSecondary,
    tertiary = VaultTertiary,
    background = VaultDarkBackground,
    surface = VaultDarkSurface,
    error = VaultError,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0288D1),
    secondary = Color(0xFF00897B),
    tertiary = Color(0xFF8E24AA),
    background = Color(0xFFF5F5F5),
    surface = Color(0xFFFFFFFF),
    error = Color(0xFFD32F2F),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color.Black,
    onSurface = Color.Black
)

@Composable
fun TeleVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

fun categoryColor(category: String): Color {
    return when (category.lowercase()) {
        "images", "image", "photo" -> Color(0xFF4CAF50)
        "documents", "document", "pdf" -> Color(0xFF2196F3)
        "videos", "video", "media" -> Color(0xFFFF9800)
        "audio", "music" -> Color(0xFFE91E63)
        "archives", "zip" -> Color(0xFF9C27B0)
        else -> Color(0xFF607D8B)
    }
}

fun categoryIcon(category: String): ImageVector {
    return when (category.lowercase()) {
        "images", "image", "photo" -> Icons.Default.Image
        "documents", "document", "pdf" -> Icons.Default.Description
        "videos", "video", "media" -> Icons.Default.Movie
        "audio", "music" -> Icons.Default.MusicNote
        "archives", "zip" -> Icons.Default.FolderZip
        else -> Icons.Default.InsertDriveFile
    }
}

fun folderAccentColor(index: Int): Color {
    val colors = listOf(
        Color(0xFF00E5FF),
        Color(0xFF00C853),
        Color(0xFFFFAB00),
        Color(0xFFAB47BC),
        Color(0xFF29B6F6),
        Color(0xFFFF5252)
    )
    return colors[index % colors.size]
}
