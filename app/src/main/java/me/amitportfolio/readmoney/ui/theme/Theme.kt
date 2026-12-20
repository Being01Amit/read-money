package me.amitportfolio.readmoney.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import me.amitportfolio.readmoney.R

/** The design's colour tokens, under the same names. Light and dark were both measured for contrast. */
@Immutable
data class Colours(
    val page: Color, val surface: Color, val sunken: Color, val selected: Color,
    val ink: Color, val inkPressed: Color, val attentionSoft: Color, val error: Color, val inverse: Color,
    val text: Color, val textSecondary: Color, val textInk: Color, val onInk: Color, val textAttention: Color,
    /** Money in. Never used for anything else. */
    val textIn: Color,
    /** Errors only. Spending is never red. */
    val textError: Color,
    val onError: Color, val onInverse: Color, val inverseAction: Color,
    val rule: Color, val strong: Color,
    val spend: Color, val previous: Color, val moneyIn: Color, val today: Color, val track: Color,
    /** Accounts and apps, in a fixed order that colour-blind people can tell apart. The last one is for unknown. */
    val sources: List<Color>,
    val isDark: Boolean,
)

private val Light = Colours(
    page = Color(0xFFF2F5FC), surface = Color(0xFFFFFFFF), sunken = Color(0xFFE9EEF9), selected = Color(0xFFDCE3F8),
    ink = Color(0xFF23307A), inkPressed = Color(0xFF33429A), attentionSoft = Color(0xFFFDF1D6), error = Color(0xFFB3261E), inverse = Color(0xFF161D3F),
    text = Color(0xFF161D3F), textSecondary = Color(0xFF55608A), textInk = Color(0xFF23307A), onInk = Color(0xFFFFFFFF), textAttention = Color(0xFF8A5A00),
    textIn = Color(0xFF0B7A5E), textError = Color(0xFFB3261E), onError = Color(0xFFFFFFFF), onInverse = Color(0xFFF2F5FC), inverseAction = Color(0xFFF0B544),
    rule = Color(0xFFC9D3EC), strong = Color(0xFF7480A8),
    spend = Color(0xFF23307A), previous = Color(0xFF95A4D6), moneyIn = Color(0xFF0B7A5E), today = Color(0xFFE5A11C), track = Color(0xFFE9EEF9),
    sources = listOf(Color(0xFF3F51C8), Color(0xFFC77A00), Color(0xFF8E3FA8), Color(0xFF5B8C1E), Color(0xFFA83A6E), Color(0xFF7E88A8)),
    isDark = false,
)

private val Dark = Colours(
    page = Color(0xFF0F1530), surface = Color(0xFF182044), sunken = Color(0xFF222C57), selected = Color(0xFF2E3A6E),
    ink = Color(0xFFAEBBFF), inkPressed = Color(0xFFC9D2FF), attentionSoft = Color(0xFF3B2F12), error = Color(0xFFFFB4AB), inverse = Color(0xFFE9ECFA),
    text = Color(0xFFE9ECFA), textSecondary = Color(0xFFA3ADD3), textInk = Color(0xFFAEBBFF), onInk = Color(0xFF0F1530), textAttention = Color(0xFFF0B544),
    textIn = Color(0xFF5FD0AE), textError = Color(0xFFFFB4AB), onError = Color(0xFF0F1530), onInverse = Color(0xFF161D3F), inverseAction = Color(0xFF23307A),
    rule = Color(0xFF33407A), strong = Color(0xFF7C88BC),
    spend = Color(0xFFAEBBFF), previous = Color(0xFF56649C), moneyIn = Color(0xFF5FD0AE), today = Color(0xFFF0B544), track = Color(0xFF222C57),
    sources = listOf(Color(0xFF7688F0), Color(0xFFC08A1C), Color(0xFFA765C4), Color(0xFF7BA03A), Color(0xFFC75F93), Color(0xFF8D97BD)),
    isDark = true,
)

@OptIn(ExperimentalTextApi::class)
private fun anek(weight: FontWeight) =
    Font(R.font.anek_latin, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), FontVariation.width(100f)))

private val Anek = FontFamily(anek(FontWeight.Normal), anek(FontWeight.Medium), anek(FontWeight.SemiBold))

/** Anek's digits differ in width, so amounts that line up in columns use Noto Sans. */
private val Figures = FontFamily(Font(R.font.noto_sans_figures_medium, FontWeight.Medium), Font(R.font.noto_sans_figures_semibold, FontWeight.SemiBold))

private fun style(family: FontFamily, weight: FontWeight, size: Int, line: Int) = TextStyle(
    fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** The design's type styles, under the same names. */
object Type {
    val amountHero = style(Anek, FontWeight.SemiBold, 40, 44)
    val amountLarge = style(Anek, FontWeight.SemiBold, 28, 32)
    val titleScreen = style(Anek, FontWeight.SemiBold, 22, 28)
    val titleSection = style(Anek, FontWeight.SemiBold, 18, 24)
    val bodyLarge = style(Anek, FontWeight.Normal, 16, 24)
    val bodyStrong = style(Anek, FontWeight.Medium, 16, 24)
    val bodySmall = style(Anek, FontWeight.Normal, 14, 20)
    val labelLarge = style(Anek, FontWeight.SemiBold, 16, 24)
    val labelMedium = style(Anek, FontWeight.Medium, 14, 20)
    val labelSmall = style(Anek, FontWeight.Medium, 12, 16)
    val figuresRow = style(Figures, FontWeight.SemiBold, 15, 24)
    val figuresSmall = style(Figures, FontWeight.Medium, 13, 20)
    val figuresAxis = style(Figures, FontWeight.Medium, 12, 16)
}

private val LocalColours = staticCompositionLocalOf { Light }

val colours: Colours
    @Composable @ReadOnlyComposable get() = LocalColours.current

@Composable
fun ReadMoneyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) Dark else Light
    // Material's own parts, such as the clock and the sheets, take the same colours.
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = c.ink, onPrimary = c.onInk, primaryContainer = c.selected, onPrimaryContainer = c.textInk,
        secondary = c.ink, onSecondary = c.onInk, secondaryContainer = c.selected, onSecondaryContainer = c.textInk,
        tertiary = c.ink, onTertiary = c.onInk, tertiaryContainer = c.selected, onTertiaryContainer = c.textInk,
        background = c.page, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.sunken, onSurfaceVariant = c.textSecondary, surfaceTint = c.surface,
        surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface, surfaceContainer = c.surface, surfaceContainerHigh = c.surface, surfaceContainerHighest = c.sunken,
        error = c.error, onError = c.onError, outline = c.strong, outlineVariant = c.rule, inverseSurface = c.inverse, inverseOnSurface = c.onInverse,
    )
    val typography = Typography(
        bodyLarge = Type.bodyLarge, bodyMedium = Type.bodySmall, bodySmall = Type.bodySmall, titleLarge = Type.titleScreen, titleMedium = Type.titleSection,
        labelLarge = Type.labelLarge, labelMedium = Type.labelMedium, labelSmall = Type.labelSmall, displayLarge = Type.amountHero, headlineMedium = Type.amountLarge,
    )
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(LocalColours provides c, LocalCalm provides rememberCalm(), LocalContentColor provides c.text, LocalTextStyle provides Type.bodyLarge, content = content)
    }
}
