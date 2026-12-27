package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeId(
    val id: String,
    val displayName: String,
    val description: String,
    val isDark: Boolean,
    val colorScheme: ColorScheme,
    val accentPreview: Color,
    val secondaryPreview: Color,
    val bgPreview: Color
) {
    OBSIDIAN(
        id = "obsidian",
        displayName = "Gelap Vinyl",
        description = "Arang lembut dengan aksen koral hangat.",
        isDark = true,
        colorScheme = ObsidianDarkColorScheme,
        accentPreview = Color(0xFFFF6B4A),
        secondaryPreview = Color(0xFF4FD1C5),
        bgPreview = Color(0xFF0F0F13)
    ),
    OCEAN(
        id = "ocean",
        displayName = "Samudra Malam",
        description = "Biru malam dalam dengan kilau sian elektrik.",
        isDark = true,
        colorScheme = OceanDarkColorScheme,
        accentPreview = Color(0xFF38BDF8),
        secondaryPreview = Color(0xFFA78BFA),
        bgPreview = Color(0xFF07111C)
    ),
    TERRACOTTA_LIGHT(
        id = "terracotta_light",
        displayName = "Fajar Kertas",
        description = "Terang hangat bernuansa krem dan terakota.",
        isDark = false,
        colorScheme = TerracottaLightColorScheme,
        accentPreview = Color(0xFFC84B31),
        secondaryPreview = Color(0xFF2D6A4F),
        bgPreview = Color(0xFFFBF8F3)
    ),
    EMERALD(
        id = "emerald",
        displayName = "Rimba Zamrud",
        description = "Hijau pinus gelap dengan cahaya emas lembut.",
        isDark = true,
        colorScheme = EmeraldDarkColorScheme,
        accentPreview = Color(0xFF34D399),
        secondaryPreview = Color(0xFFFBBF24),
        bgPreview = Color(0xFF0A1410)
    );

    companion object {
        fun fromId(id: String?): AppThemeId =
            entries.firstOrNull { it.id == id } ?: OBSIDIAN
    }
}

enum class LyricsScale(val id: String, val sizeSp: Float, val lineHeightSp: Float) {
    NORMAL("normal", 19f, 28f),
    LARGE("large", 23f, 34f),
    XL("xl", 27f, 40f);

    companion object {
        fun fromId(id: String?): LyricsScale =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

val AlunanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AlunanTheme(
    themeId: AppThemeId = AppThemeId.OBSIDIAN,
    content: @Composable () -> Unit
) {
    val colorScheme = themeId.colorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !themeId.isDark
                controller.isAppearanceLightNavigationBars = !themeId.isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AlunanTypography,
        shapes = AlunanShapes,
        content = content
    )
}
