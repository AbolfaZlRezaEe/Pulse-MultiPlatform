package org.abolestan.pulsios.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.abolestan.pulsios.format.TokenKind
import org.abolestan.pulsios.ui.motion.LocalReducedMotion
import org.abolestan.pulsios.ui.motion.PressIndication

private val lightColors = InspectorColors(
    isDark = false,
    background = Color.White,
    groupedBackground = Color(0xFFF2F2F7),
    card = Color.White,
    sheet = Color(0xFFF2F2F7),
    primary = Color.Black,
    secondary = Color(0xFF8A8A8E),
    tertiary = Color(0xFFC4C4C6),
    separator = Color(0xFFE6E6E7),
    fill = Color(0xFFEEEEEF),
    glass = Color(0xF7FFFFFF),
    glassBorder = Color(0x14000000),
    red = Color(0xFFFF383C),
    green = Color(0xFF34C759),
    accent = Color(0xFF0E8A7E),
    onAccent = Color.White,
    accentSoft = Color(0xFFE1F1EF),
    field = Color(0xFFE4E4EA),
    button = Color.White,
    orange = Color(0xFFFF8D28),
    indigo = Color(0xFF6155F5),
    pink = Color(0xFFFF2D55),
    purple = Color(0xFFCB30E0),
    yellow = Color(0xFFFFCC00),
    teal = Color(0xFF00C3D0),
    gray2 = Color(0xFFAEAEB2),
    gray3 = Color(0xFFC7C7CC),
    gray4 = Color(0xFFD1D1D6),
    punctuation = Color(0xFF71808D),
    number = Color(0xFF1C00CF),
)

private val darkColors = InspectorColors(
    isDark = true,
    background = Color.Black,
    groupedBackground = Color.Black,
    card = Color(0xFF1C1C1E),
    sheet = Color(0xFF1C1C1E),
    primary = Color.White,
    secondary = Color(0xFF8D8D93),
    tertiary = Color(0xFF55555A),
    separator = Color(0xFF303033),
    fill = Color(0xFF242426),
    glass = Color(0xF7202022),
    glassBorder = Color(0x26FFFFFF),
    red = Color(0xFFFF4245),
    green = Color(0xFF30D158),
    accent = Color(0xFF45C7B8),
    onAccent = Color(0xFF00201C),
    accentSoft = Color(0xFF12332F),
    field = Color(0xFF1C1C1E),
    button = Color(0xFF2C2C2E),
    orange = Color(0xFFFF9230),
    indigo = Color(0xFF6D7CFF),
    pink = Color(0xFFFF375F),
    purple = Color(0xFFDB34F2),
    yellow = Color(0xFFFFD600),
    teal = Color(0xFF00D2E0),
    gray2 = Color(0xFF636366),
    gray3 = Color(0xFF48484A),
    gray4 = Color(0xFF3A3A3C),
    punctuation = Color(0xFF71808D),
    number = Color(0xFFD0BF69),
)

internal val LocalInspectorColors = staticCompositionLocalOf { lightColors }

@Composable
internal fun InspectorTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (isDark) darkColors else lightColors
    val scheme = if (isDark) {
        darkColorScheme(primary = colors.accent, onPrimary = colors.onAccent, surface = colors.card, background = colors.background)
    } else {
        lightColorScheme(primary = colors.accent, onPrimary = colors.onAccent, surface = colors.card, background = colors.background)
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalInspectorColors provides colors,
            LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalIndication provides PressIndication(
                color = colors.primary.copy(alpha = 0.1f),
                isReduced = LocalReducedMotion.current,
            ),
            content = content,
        )
    }
}

internal fun textStyle(
    size: Int,
    color: Color,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = (size * 1.25f).sp,
): TextStyle = TextStyle(
    color = color,
    fontSize = size.sp,
    fontWeight = weight,
    lineHeight = lineHeight,
    letterSpacing = 0.sp,
)

internal fun monoStyle(
    size: Int,
    color: Color,
): TextStyle = textStyle(
    size = size,
    color = color,
    lineHeight = (size * 1.42f).sp,
).copy(fontFamily = FontFamily.Monospace)

internal fun tokenColor(
    kind: TokenKind,
    colors: InspectorColors,
): Color = when (kind) {
    TokenKind.PLAIN, TokenKind.KEY -> colors.primary
    TokenKind.PUNCTUATION -> colors.punctuation
    TokenKind.STRING, TokenKind.TAG, TokenKind.ERROR -> colors.red
    TokenKind.NUMBER, TokenKind.ATTRIBUTE -> colors.number
    TokenKind.KEYWORD -> colors.pink
    TokenKind.HEADING, TokenKind.SECONDARY -> colors.secondary
}
