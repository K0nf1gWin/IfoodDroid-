package com.k0nf1g.ifooddroid

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.sp

/*
 * Visual "rua à noite": asfalto azul-escuro, luz de poste âmbar como cor principal,
 * verde para lucro e vermelho só para prejuízo e alertas.
 * Números em fonte condensada, como o painel da scooter.
 */
val Asfalto = Color(0xFF111A24)
val AsfaltoClaro = Color(0xFF1A2633)
val Faixa = Color(0xFF263547)
val Poste = Color(0xFFF2A93B)
val PosteEscuro = Color(0xFF3A2A10)
val Lucro = Color(0xFF4FD1A1)
val Alerta = Color(0xFFFF5A5F)
val Neblina = Color(0xFF8FA1B5)
val Branco = Color(0xFFEFF3F7)

// Compatibilidade com o código antigo
val IfoodRed = Alerta
val Verde = Lucro

val Condensada: FontFamily = FontFamily(
    Typeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL))
)

private val cores = darkColorScheme(
    primary = Poste,
    onPrimary = Color(0xFF1C1300),
    primaryContainer = PosteEscuro,
    onPrimaryContainer = Poste,
    secondary = Lucro,
    onSecondary = Color(0xFF00281A),
    background = Asfalto,
    onBackground = Branco,
    surface = Asfalto,
    onSurface = Branco,
    surfaceVariant = AsfaltoClaro,
    onSurfaceVariant = Neblina,
    surfaceContainer = AsfaltoClaro,
    surfaceContainerHigh = AsfaltoClaro,
    surfaceContainerHighest = Faixa,
    surfaceContainerLow = AsfaltoClaro,
    outline = Faixa,
    outlineVariant = Faixa,
    error = Alerta
)

private val tipos = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Condensada, fontWeight = FontWeight.Bold),
        displayMedium = displayMedium.copy(fontFamily = Condensada, fontWeight = FontWeight.Bold),
        displaySmall = displaySmall.copy(fontFamily = Condensada, fontWeight = FontWeight.Bold),
        headlineLarge = headlineLarge.copy(fontFamily = Condensada, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = Condensada, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = Condensada, fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontFamily = Condensada, fontWeight = FontWeight.Bold, fontSize = 24.sp)
    )
}

/** Números grandes do painel. */
val Painel = TextStyle(fontFamily = Condensada, fontWeight = FontWeight.Bold)

@Composable
fun IfoodDroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = cores, typography = tipos, content = content)
}
