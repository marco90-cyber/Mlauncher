package com.marco.mlauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

// ---------- Fluent (come Windows 11, preso da MLMeteo) ----------
/** opacità di base del materiale Fluent (a trasparenza 60%) */
const val FLUENT_ALPHA = 0.90f

/** Fluent segue il tema del launcher: chiaro o scuro. */
@Composable
fun fluentDark(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/**
 * Colori Fluent, presi da MLMeteo (gli stessi del suo widget meteo): superfici quasi neutre con
 * appena un velo del colore scelto (sfondo o personale), elementi un gradino più marcati,
 * accento solo su icone e simboli (smorzato nel chiaro, più vivo nello scuro), testo neutro.
 */
data class FluentColors(
    val dark: Boolean, val bg: Color, val card: Color, val card2: Color,
    val ink: Color, val inkDim: Color, val outline: Color,
    val accent: Color, val container: Color, val onContainer: Color
)

/** Il colore "200" della tavolozza (come system_accent1_200 usato da MLMeteo), da qualunque schema. */
fun fluentSeed(c: androidx.compose.material3.ColorScheme): Color =
    if (c.surface.luminance() < 0.5f) c.primary else c.inversePrimary

/** Stessa ricetta di buildColors() di MLMeteo. */
fun fluentColors(dark: Boolean, accent: Color): FluentColors = if (dark) {
    val card = lerp(Color(0xFF1F1E26), accent, 0.07f)
    val container = lerp(card, accent, 0.38f)
    FluentColors(
        dark = true,
        bg = lerp(Color(0xFF131218), accent, 0.04f), card = card, card2 = lerp(Color(0xFF2A2932), accent, 0.10f),
        ink = Color(0xFFE6E1EC), inkDim = Color(0xFFC9C5D0), outline = Color(0xFF3A3944),
        accent = accent, container = container,
        onContainer = if (container.luminance() > 0.45f) Color(0xFF16151C) else Color.White
    )
} else {
    val a = if (accent.luminance() > 0.35f) lerp(accent, Color.Black, 0.45f) else accent
    FluentColors(
        dark = false,
        bg = lerp(Color(0xFFFBF9FE), a, 0.03f), card = lerp(Color(0xFFF1EFF6), a, 0.06f), card2 = lerp(Color(0xFFE4E2EC), a, 0.10f),
        ink = Color(0xFF1C1B21), inkDim = Color(0xFF47464F), outline = Color(0xFFCAC7D3),
        accent = a, container = lerp(Color.White, a, 0.30f), onContainer = Color(0xFF16151C)
    )
}

@Composable
fun fluentColors(dark: Boolean = fluentDark()): FluentColors = fluentColors(dark, fluentSeed(MaterialTheme.colorScheme))

/** Fondo delle schede Fluent (dock, cartelle, menu, pannelli): come la card del widget di MLMeteo. */
@Composable
fun fluentBase(dark: Boolean = fluentDark()): Color = fluentColors(dark).card

/** Bordo sottile delle schede Fluent: un gradino della stessa tinta, appena visibile. */
@Composable
fun fluentOutline(dark: Boolean = fluentDark()): Color = fluentColors(dark).card2

// ---------- Sense (come i telefoni HTC: grafite lucida con il bordo d'argento) ----------
/** grafite dei pannelli Sense: sempre scura, come i widget dei telefoni HTC */
val SENSE_BASE = Color(0xFF1F2023)
const val SENSE_ALPHA = 0.90f

/** Pannello Sense: grafite con la luce in alto, filo d'argento sul bordo (più chiaro in alto). */
fun Modifier.senseLook(shape: Shape, opacity: Int = 60): Modifier {
    val a = (SENSE_ALPHA * opacity / 60f).coerceIn(0.35f, 1f)
    return this.clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(Color(0xFF4A4D52).copy(alpha = a), Color(0xFF26282B).copy(alpha = a), SENSE_BASE.copy(alpha = a), Color(0xFF111214).copy(alpha = a))
            )
        )
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.10f), 0.45f to Color.Transparent))
        .border(1.dp, Brush.verticalGradient(listOf(Color(0xFFB9BCC1), Color(0xFF55585D), Color(0xFF0A0A0B))), shape)
}

/** Base e densità di un materiale (il vetro liquido ha un disegno suo, vedi [liquidGlass]). */
@Composable
fun matBase(style: String, glassAlpha: Float = 0.28f): Pair<Color, Float> = when (style) {
    "fluent" -> fluentBase() to FLUENT_ALPHA
    "sense" -> SENSE_BASE to SENSE_ALPHA
    "pill" -> MaterialTheme.colorScheme.surfaceContainer to 0.85f
    else -> Color.White to glassAlpha
}

/** Aspetto di un elemento con il suo materiale (niente se "standard" o "nessuno"): Home e anteprime nelle impostazioni. */
@Composable
fun Modifier.matLook(m: Mat, corner: Dp, shape: Shape? = null, minOpacity: Int = 0): Modifier {
    if (m.plain) return this
    val opacity = maxOf(m.opacity, minOpacity)
    val sh = shape ?: RoundedCornerShape(corner)
    if (m.style == "liquid") return this.liquidGlass(corner, sh, opacity = opacity / 100f)
    if (m.style == "sense") return this.senseLook(sh, opacity)
    val (base, a) = matBase(m.style)
    var out = this.clip(sh).background(base.copy(alpha = (a * opacity / 60f).coerceIn(0f, 1f)))
    // Fluent: bordo sottile e neutro, come le schede di Windows 11 (e di MLMeteo)
    if (m.style == "fluent") out = out.border(1.dp, fluentOutline(), sh)
    if (m.glass) {
        val k = (0.4f + opacity / 100f).coerceIn(0.4f, 1.2f)
        out = out
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.30f * k), Color.Transparent, Color.White.copy(alpha = 0.08f * k))
                )
            )
            .border(
                1.2.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.40f))
                ),
                sh
            )
    }
    return out
}

/** Colore del testo leggibile sopra un elemento con questo materiale appoggiato sullo sfondo (es. indicatore di pagina). */
@Composable
fun matContentColor(m: Mat): Color {
    if (m.plain) return Color.White
    if (m.style == "liquid") return if (LocalGlassDarkText.current) Color(0xFF15171C) else Color.White
    val (base, a) = matBase(m.style)
    // lo sfondo vero dietro (non un grigio immaginato): con il tema scuro e uno sfondo chiaro, o il contrario,
    // il testo resta leggibile
    return bestTextOn(overColor(base, (a * m.opacity / 60f).coerceIn(0f, 1f), backdropTone()))
}

/** Forme disponibili per l'icona delle cartelle. */
val FOLDER_SHAPES = listOf(
    "squircle" to "Squircle",
    "circle" to "Cerchio",
    "rounded" to "Quadrato arrotondato",
    "square" to "Quadrato",
    "teardrop" to "Goccia",
    "leaf" to "Foglia"
)

fun folderShapeOf(key: String): Shape = when (key) {
    "circle" -> androidx.compose.foundation.shape.CircleShape
    "rounded" -> RoundedCornerShape(20)
    "square" -> RoundedCornerShape(4)
    "teardrop" -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 6, bottomStartPercent = 50)
    "leaf" -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 6, bottomEndPercent = 50, bottomStartPercent = 6)
    else -> RoundedCornerShape(32)
}

/** Margine interno perché le mini icone non vengano tagliate dalle forme più tonde. */
fun folderShapeInset(key: String): Float = when (key) {
    "circle" -> 0.17f
    "teardrop", "leaf" -> 0.13f
    else -> 0.10f
}

/** Materiale delle icone delle cartelle (null = il loro aspetto proprio). */
val LocalFolderMat = androidx.compose.runtime.compositionLocalOf<Mat?> { null }

/** Colore (stimato) del fondo su cui stanno i testi del pannello corrente: null = non noto. */
val LocalPanelBg = androidx.compose.runtime.staticCompositionLocalOf<Color?> { null }

/** [c] se si legge sul fondo del pannello corrente, altrimenti la stessa tinta schiarita o scurita quanto basta. */
@Composable
fun onPanel(c: Color, min: Double = 4.5): Color = LocalPanelBg.current?.let { readableOn(c, it, min) } ?: c

/** Colore risultante di un materiale (stile e opacità) appoggiato su [under]. */
@Composable
fun matPanelColor(style: String, opacity: Int, glass: Boolean, under: Color): Color {
    val (base, a0) = matBase(style)
    var c = overColor(base, (a0 * opacity / 60f).coerceIn(0f, 1f), under)
    if (glass) c = overColor(Color.White, 0.12f * (0.4f + opacity / 100f).coerceIn(0.4f, 1.2f), c)
    return c
}
