package com.marco.mlauncher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow

/**
 * Il trascinamento sulla Home: dove si trovano davvero le icone, l'elemento che segue il dito e il suo volo
 * fino al posto finale. Durate e curve del rilascio sono quelle di Launcher3 / Lawnchair (DragLayer.animateView,
 * config_dropAnim*, licenza Apache 2.0).
 */

/** Posizioni vere (sullo schermo) delle icone e dei widget, chieste solo quando servono. */
class ItemSpots {
    private val map = HashMap<String, LayoutCoordinates>()

    fun put(id: String, c: LayoutCoordinates) { map[id] = c }

    private fun live(id: String): LayoutCoordinates? = map[id]?.takeIf { it.isAttached }

    fun center(id: String): Offset? =
        live(id)?.let { it.localToRoot(Offset(it.size.width / 2f, it.size.height / 2f)) }

    /** Punto di un elemento (coordinate locali) riportato sullo schermo. */
    fun toRoot(id: String, local: Offset): Offset = live(id)?.localToRoot(local) ?: local

    fun size(id: String): Size? =
        live(id)?.let { Size(it.size.width.toFloat(), it.size.height.toFloat()) }?.takeIf { it.minDimension > 0f }
}

/** Trascinamento in corso. [origin] e [size]: dov'era e quanto era grande l'elemento (null = arriva dal cassetto). */
class DragState(val item: HomeItem, start: Offset, val origin: Offset? = null, val size: Size? = null) {
    var pos by mutableStateOf(start)
    /** id delle altre app raccolte toccandole con un secondo dito */
    val collected = mutableStateListOf<String>()
}

/** Elemento appena lasciato che vola al suo posto. [toId] null = non è su questa pagina: svanisce; [into]: entra in una cartella. */
class Settling(val drag: DragState, val toId: String?, val into: Boolean) {
    val progress = Animatable(0f)
}

/** Direzione dell'accenno (lunghezza 1) per uno spostamento di [dx], [dy] celle. */
fun hintDirection(dx: Int, dy: Int): Pair<Float, Float> {
    val len = kotlin.math.hypot(dx.toFloat(), dy.toFloat())
    return if (len == 0f) 0f to 0f else dx / len to dy / len
}

/** Quanto si sposta chi sta per fare posto, in frazione di cella (reorderPreviewAnimationMagnitude di Launcher3: 12% dell'icona). */
const val HINT_AMOUNT = 0.08f

private const val DROP_MIN_MS = 100
private const val DROP_MAX_MS = 500
private const val DROP_MAX_DIST = 800f

/** DECELERATE_1_5 di Launcher3. */
private val Decelerate15 = Easing { 1f - (1f - it).pow(3f) }

/** Durata del rilascio in base alla distanza, come in Launcher3. */
fun dropDuration(distancePx: Float): Int {
    val k = if (distancePx < DROP_MAX_DIST) Decelerate15.transform(distancePx / DROP_MAX_DIST) else 1f
    return (DROP_MAX_MS * k).toInt().coerceAtLeast(DROP_MIN_MS)
}

/** Fa volare l'elemento lasciato al suo posto; finisce quando è arrivato. */
suspend fun Settling.fly(spots: ItemSpots, speed: Float) {
    // un fotogramma: la Home ha già messo l'elemento nel posto nuovo
    androidx.compose.runtime.withFrameNanos { }
    val to = toId?.let { spots.center(it) }
    val ms = if (to == null) Motion.FADE else dropDuration((to - drag.pos).getDistance())
    progress.animateTo(1f, tween((ms * speed).toInt().coerceAtLeast(1), easing = Decelerate15))
}

/** Raggio entro cui si crea una cartella: a metà tra il bordo della cella e quello dell'icona (CellLayout.getFolderCreationRadius). */
fun folderRadius(cellHalf: Float, iconSize: Float): Float = (cellHalf + 0.92f * iconSize / 2f) / 2f

/**
 * L'elemento trascinato. La posizione si legge solo in fase di disegno: muovere il dito non ricompone niente.
 * Parte da dov'era l'icona, con la sua grandezza vera, e in un attimo si centra sotto il dito.
 */
@Composable
fun DragGhost(d: DragState, settling: Settling?, vm: LauncherViewModel, spots: ItemSpots, cell: Size) {
    val density = LocalDensity.current
    val cs = MaterialTheme.colorScheme
    val s = vm.settings
    val di = d.item
    val block = di.spanX > 1 || di.spanY > 1
    val sz = d.size ?: if (block) Size(cell.width * di.spanX, cell.height * di.spanY)
    else with(density) { (64.dp * s.iconScale).toPx() }.let { Size(it, it) }
    val liftTo = if (block) 1.04f else 1.12f
    val lift = remember { Animatable(1f) }
    val grab = remember { Animatable(if (d.origin == null) 1f else 0f) }
    LaunchedEffect(Unit) { lift.animateTo(liftTo, spring(dampingRatio = 0.55f, stiffness = 520f)) }
    LaunchedEffect(Unit) { grab.animateTo(1f, tween(Motion.REORDER, easing = Motion.StandardDecelerate)) }
    Box(
        Modifier
            .size(with(density) { sz.width.toDp() }, with(density) { sz.height.toDp() })
            .graphicsLayer {
                var c = d.origin?.let { lerp(it, d.pos, grab.value) } ?: d.pos
                var sc = lift.value
                if (settling != null) {
                    val p = settling.progress.value
                    val to = settling.toId?.let { spots.center(it) }
                    if (to != null) c = lerp(c, to, p)
                    val end = when {
                        settling.into -> 0.4f
                        to != null -> (settling.toId?.let { spots.size(it) }?.width ?: sz.width) / sz.width
                        else -> 0.8f
                    }
                    sc += (end - sc) * p
                    alpha = when {
                        to == null -> 1f - p
                        settling.into -> ((1f - p) / 0.35f).coerceIn(0f, 1f)
                        else -> 1f
                    }
                }
                translationX = c.x - sz.width / 2f
                translationY = c.y - sz.height / 2f
                scaleX = sc
                scaleY = sc
                // l'ombra solo ai widget: dietro alle icone di forma tonda si vedeva un quadrato
                if (block) {
                    shadowElevation = 14.dp.toPx() * ((sc - 1f) / (liftTo - 1f)).coerceIn(0f, 1f)
                    shape = RoundedCornerShape(28.dp)
                }
            }
    ) {
        val iconDp = with(density) { sz.width.toDp() }
        when (di) {
            is AppItem -> {
                d.collected.take(3).mapNotNull { vm.apps[it.removePrefix("app:")] }.forEachIndexed { i, a ->
                    Box(Modifier.offset((6 * (i + 1)).dp, (6 * (i + 1)).dp).alpha(0.85f)) { AppIcon(a, iconDp, s.themedIcons) }
                }
                vm.apps[di.appId]?.let { a -> AppIcon(a, iconDp, s.themedIcons) }
                if (d.collected.isNotEmpty()) {
                    Box(
                        Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(cs.primary),
                        contentAlignment = Alignment.Center
                    ) { Text("${d.collected.size + 1}", color = cs.onPrimary, fontSize = 12.sp) }
                }
            }
            is FolderItem -> if (!di.big) FolderIcon(di, vm.apps, iconDp, s.themedIcons)
            else Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(32.dp)).background(cs.surfaceContainerHigh.copy(alpha = 0.8f))
            )
            else -> {
                // il widget vero (fotografato all'inizio del trascinamento)
                val snap = vm.dragSnapshot?.takeIf { it.first == di.id }?.second
                if (snap != null) androidx.compose.foundation.Image(
                    bitmap = snap,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))
                ) else Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainerHigh.copy(alpha = 0.6f))
                )
            }
        }
    }
}
