package com.iptv.player.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.iptv.player.R

/** Condensed numerals: the channel-number voice of the app. */
val NumFont = FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL))

class Palette(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val darkBg: Color,
    val darkSurface: Color,
    val lightBg: Color,
    val bgRes: Int? = null,
)

// Flat "control room" palettes: warm-neutral ink grounds, one signal accent each. No wallpaper art.
val Palettes = listOf(
    Palette("بنفسجي", Color(0xFF7C5CFF), Color(0xFFE0479E), Color(0xFF08080F), Color(0xFF15151F), Color(0xFFF4F3FB)),
    Palette("عنبر", Color(0xFFFFB020), Color(0xFFFF7A3D), Color(0xFF0E0D0B), Color(0xFF191714), Color(0xFFF7F3EA)),
    Palette("زمردي", Color(0xFF10C98F), Color(0xFF22D3EE), Color(0xFF060F0D), Color(0xFF0C1A17), Color(0xFFEFF8F5)),
    Palette("وردي", Color(0xFFFF4D8D), Color(0xFFB04DFF), Color(0xFF110811), Color(0xFF1B0F1C), Color(0xFFFBF0F5)),
    Palette("أحمر", Color(0xFFFF3B5C), Color(0xFFFF8A4D), Color(0xFF110708), Color(0xFF1C0E10), Color(0xFFFBF0F1)),
    Palette("سماوي", Color(0xFF22D3EE), Color(0xFF4F7CFF), Color(0xFF05101A), Color(0xFF0B1B29), Color(0xFFEFF7FB)),
    // Dark blue: navy ground in dark mode, blue-tinted paper in light mode, same two accents in both.
    Palette("أزرق داكن", Color(0xFF2F6BFF), Color(0xFF38BDF8), Color(0xFF050B1A), Color(0xFF0D1730), Color(0xFFEDF2FD)),
)

class Extras(val dark: Boolean, val palette: Palette)

val LocalExtras = staticCompositionLocalOf { Extras(true, Palettes[0]) }

@Composable
fun IptvTheme(themeId: Int, dark: Boolean, rtl: Boolean = true, content: @Composable () -> Unit) {
    val p = Palettes[themeId.coerceIn(0, Palettes.lastIndex)]
    val onPrimary = if (p.primary.luminance() > 0.4f) Color(0xFF101010) else Color.White
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.primary, onPrimary = onPrimary,
            secondary = p.secondary, onSecondary = Color(0xFF101010),
            background = p.darkBg, onBackground = Color(0xFFEEF1FA),
            surface = p.darkSurface, onSurface = Color(0xFFEEF1FA),
            surfaceVariant = Color(0xFF1E1E2C), onSurfaceVariant = Color(0xFF8E97B3),
            outline = Color(0xFF263050),
        )
    } else {
        lightColorScheme(
            primary = p.primary, onPrimary = onPrimary,
            secondary = p.secondary, onSecondary = Color(0xFF101010),
            background = p.lightBg, onBackground = Color(0xFF121626),
            surface = Color.White, onSurface = Color(0xFF121626),
            surfaceVariant = Color(0xFFE9ECF7), onSurfaceVariant = Color(0xFF55607F),
            outline = Color(0xFFB9C0D8),
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val w = (view.context as? android.app.Activity)?.window
            if (w != null) {
                val c = WindowCompat.getInsetsController(w, view)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(
        LocalExtras provides Extras(dark, p),
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Flat ground. The only depth is a faint accent glow at the top edge, like a screen left on in a dark room. */
@Composable
fun AppBackground(modifier: Modifier = Modifier) {
    val ex = LocalExtras.current
    val p = ex.palette
    Box(
        modifier.fillMaxSize().background(if (ex.dark) p.darkBg else p.lightBg)
            .background(Brush.verticalGradient(listOf(p.primary.copy(alpha = if (ex.dark) 0.20f else 0.10f), Color.Transparent), endY = 700f))
    )
}
