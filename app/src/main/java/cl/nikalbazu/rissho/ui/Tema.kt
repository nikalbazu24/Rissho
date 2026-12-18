package cl.nikalbazu.rissho.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import cl.nikalbazu.rissho.R

/** Los colores de Rissho de día (claro, como Plaza) y de noche (la cinta sobre azul profundo). */
data class Paleta(
    val noche: Boolean,
    val fondo: Color,
    val tinta: Color,
    val suave: Color,
    val pastilla: Color,
    val tarjeta: Color,
    val chip: Color,
    val riel: Color,
    val ficha: Color,
    val vidrio: Color,
    val hueco: Color,
    val puntos: Color,
    val ola: Color,
    val olaLinea: Color,
    val sombra: Color,
)

val Azul = Color(0xFF2F6BFF)
val Verde = Color(0xFF2FB36B)
val Naranjo = Color(0xFFD9561A)

val DIA = Paleta(
    noche = false,
    fondo = Color(0xFFEDF1F6), tinta = Color(0xFF1F2A44), suave = Color(0xFF5B6880), pastilla = Color.White,
    tarjeta = Color.White, chip = Color(0xFFEEF2F7), riel = Color(0xFFD7DEE9), ficha = Color.White,
    vidrio = Color(0xE6FFFFFF), hueco = Color(0xFFEDF1F6), puntos = Color(0xFFCFD8E5),
    ola = Color(0x0D2F6BFF), olaLinea = Color(0x1F2F6BFF), sombra = Color(0x1F1F2A44),
)

val NOCHE = Paleta(
    noche = true,
    fondo = Color(0xFF14183A), tinta = Color(0xFFF2F6FF), suave = Color(0xFFA9B3CF), pastilla = Color(0x1AF2F6FF),
    tarjeta = Color(0xF21E224E), chip = Color(0x1AF2F6FF), riel = Color(0x33F2F6FF), ficha = Color(0x1AF2F6FF),
    vidrio = Color(0xF0181C40), hueco = Color(0xFF161A44), puntos = Color(0x12FFFFFF),
    ola = Color(0x0BFFFFFF), olaLinea = Color(0x17FFFFFF), sombra = Color(0x40000000),
)

val LocalPaleta = staticCompositionLocalOf { DIA }

/** Fredoka: redonda y amable (títulos, tarjetas). Sora: fina y clara (hora, datos chicos). */
val Fredoka = FontFamily(
    Font(R.font.fredoka_medium, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

val Sora = FontFamily(
    Font(R.font.sora_300, FontWeight.Light),
    Font(R.font.sora_400, FontWeight.Normal),
    Font(R.font.sora_600, FontWeight.SemiBold),
)
