package app.balise.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.balise.core.model.Difficulty

/** Tokens from design/build.py. Piste colours are data, never decoration. */
object Balise {
    val Ground = Color(0xFFEAF1F7)
    val Card = Color.White
    val Ink = Color(0xFF0F1B2A)
    val Muted = Color(0xFF51606F)
    val Line = Color(0xFFEEF2F6)
    val Green = Color(0xFF1E8C45)
    val GreenDark = Color(0xFF17703A) // text-safe green on light tints (5.3:1)
    val Blue = Color(0xFF1F5FBF)
    val Red = Color(0xFFD7262E)
    val Black = Color(0xFF111111)
    val OffPiste = Color(0xFF8A9096)
    val Lift = Color(0xFFB08A00)
    val LiftBright = Color(0xFFF2C200)
    val Gold = Color(0xFF8A6C00) // icon gold with 4.4:1 on its tint
    val Purple = Color(0xFF5B3FC4)
    val Danger = Color(0xFFB3261E)
    val SwitchOff = Color(0xFF7A8B9C)
    val TintBlue = Color(0xFFDCE8F5)
    val TintGreen = Color(0xFFE3F3E8)
    val TintGold = Color(0xFFFBF1D6)
    val TintPurple = Color(0xFFEDE7FB)
    val TintRed = Color(0xFFFBE3E4)
}

fun Difficulty.color(): Color = when (this) {
    Difficulty.Green -> Balise.Green
    Difficulty.Blue -> Balise.Blue
    Difficulty.Red -> Balise.Red
    Difficulty.Black -> Balise.Black
    Difficulty.OffPiste -> Balise.OffPiste
}

val Manrope = FontFamily(
    Font(R.font.manrope, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.manrope, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.manrope, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.manrope, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)

/** Numbers only. */
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
)

val SymbolsOutline = FontFamily(Font(R.font.material_symbols_rounded, variationSettings = FontVariation.Settings(FontVariation.Setting("FILL", 0f))))
val SymbolsFilled = FontFamily(Font(R.font.material_symbols_rounded, variationSettings = FontVariation.Settings(FontVariation.Setting("FILL", 1f))))

object BaliseType {
    /** Big numbers: hero values, tiles. */
    fun num(size: Int, weight: FontWeight = FontWeight.Bold) = TextStyle(fontFamily = BarlowCondensed, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 0.95).sp)
    /** Small uppercase caption, 12 sp, letter-spaced (CAP in build.py). */
    val Cap = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 1.2.sp, color = Balise.Muted)
    val Title = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    val Body = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp)
    val Small = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, color = Balise.Muted)
}

@Composable
fun BaliseTheme(content: @Composable () -> Unit) {
    val base = TextStyle(fontFamily = Manrope)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Balise.Ink, onPrimary = Color.White, background = Balise.Ground, onBackground = Balise.Ink,
            surface = Balise.Card, onSurface = Balise.Ink, onSurfaceVariant = Balise.Muted, error = Balise.Danger,
        ),
        typography = Typography().run {
            copy(
                bodyLarge = bodyLarge.merge(base), bodyMedium = bodyMedium.merge(base), bodySmall = bodySmall.merge(base),
                titleLarge = titleLarge.merge(base), titleMedium = titleMedium.merge(base), titleSmall = titleSmall.merge(base),
                labelLarge = labelLarge.merge(base), labelMedium = labelMedium.merge(base), labelSmall = labelSmall.merge(base),
                headlineLarge = num(40), headlineMedium = num(34), headlineSmall = num(28),
            )
        },
        content = content,
    )
}

private fun num(size: Int) = BaliseType.num(size)
