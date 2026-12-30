package com.marco.mlauncher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/*
 * Benvenuto in stile Nova Launcher: un saluto, il backup, poi domande "scegline uno" con due
 * grandi anteprime affiancate (si tocca quella che piace e si passa alla domanda dopo),
 * infine "Tutto pronto" con Home predefinita e permessi facoltativi.
 */

private enum class Step { HELLO, WALLPAPER, THEME, COLORS, MODE, ICONS, DOCK, MINUS, ANIM, DONE }

@Composable
fun WelcomeScreen(vm: LauncherViewModel, host: Host) {
    val cs = MaterialTheme.colorScheme
    // si ricorda anche se Android ricrea la schermata (rotazione, ritorno dalle impostazioni dei permessi)
    var step by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(Step.HELLO) }
    var forward by remember { mutableStateOf(true) }
    // Domande che il tema scelto rende inutili o in conflitto:
    //  - con Sensation le app stanno sempre nel cassetto e al posto della dock c'è la barra a tre tasti
    //    (senza indicatore di pagina), quindi niente domande su dove mettere le app e sulla dock.
    val sense = vm.settings.launcherTheme == "sensation"
    val steps = remember(sense) {
        Step.entries.filter {
            when (it) {
                Step.MODE, Step.DOCK -> !sense
                else -> true
            }
        }
    }
    fun go(to: Step) {
        forward = to.ordinal > step.ordinal
        step = to
    }
    // il passo dopo/prima nell'ordine, anche se quello attuale è appena sparito dall'elenco (tema cambiato)
    fun next() = steps.firstOrNull { it.ordinal > step.ordinal }?.let { go(it) } ?: vm.finishWelcome()
    fun back() = steps.lastOrNull { it.ordinal < step.ordinal }?.let { go(it) }
    // alla prima installazione «indietro» sul saluto non fa nulla: un gesto per sbaglio non deve saltare tutte le domande
    val again = remember { vm.welcomeSeen }
    BackHandler { if (step != Step.HELLO) back() else if (again) vm.finishWelcome() }
    // rivedendo il benvenuto c'è già una Home: il ripristino la sostituirebbe, quindi prima si chiede
    var askRestore by remember { mutableStateOf(false) }
    if (askRestore) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askRestore = false },
        title = { Text("Ripristinare tutto da un file?") },
        text = { Text("Home, cartelle, widget e tutte le impostazioni di adesso verranno sostituiti con quelli del file.") },
        confirmButton = { TextButton(onClick = { askRestore = false; host.importBackup() }) { Text("Scegli il file") } },
        dismissButton = { TextButton(onClick = { askRestore = false }) { Text("Annulla") } }
    )
    // durante il benvenuto si impostano i valori del verticale
    LaunchedEffect(Unit) { vm.settings.previewLand = false }

    Surface(color = cs.surface, modifier = Modifier.fillMaxSize()) {
        val glowA = cs.primary.copy(alpha = 0.16f)
        val glowB = cs.tertiary.copy(alpha = 0.13f)
        Column(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(Brush.radialGradient(listOf(glowA, Color.Transparent), center = Offset(size.width * 0.9f, size.height * 0.02f), radius = size.width * 0.95f))
                    drawRect(Brush.radialGradient(listOf(glowB, Color.Transparent), center = Offset(size.width * 0.05f, size.height * 0.98f), radius = size.width * 0.9f))
                }
                .statusBarsPadding().navigationBarsPadding()
        ) {
            // barra in alto: indietro e salta
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step != Step.HELLO) TextButton(onClick = { back() }) { Text("Indietro") }
                Spacer(Modifier.weight(1f))
                if (step != Step.DONE) TextButton(onClick = { vm.finishWelcome() }) { Text("Salta") }
            }
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val d = if (forward) 1 else -1
                    (slideInHorizontally(tween(Motion.SHEET, easing = Motion.EmphasizedDecelerate)) { d * it / 3 } + fadeIn(tween(Motion.SHEET))) togetherWith
                        (slideOutHorizontally(tween(Motion.FADE, easing = Motion.EmphasizedAccelerate)) { -d * it / 3 } + fadeOut(tween(Motion.FADE)))
                },
                label = "welcome"
            ) { st ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (st) {
                        Step.HELLO -> Hello(onStart = { next() }, onBackup = { if (again) askRestore = true else host.importBackup() })
                        Step.WALLPAPER -> PickWallpaper(vm, host)
                        Step.THEME -> PickTheme(vm)
                        Step.COLORS -> PickColors(vm)
                        Step.MODE -> PickMode(vm)
                        Step.ICONS -> PickIcons(vm)
                        Step.DOCK -> PickDock(vm)
                        Step.MINUS -> PickMinus(vm, host)
                        Step.ANIM -> PickAnim(vm)
                        Step.DONE -> Done(vm, host)
                    }
                }
            }
            // avanzamento e pulsante principale
            if (step != Step.HELLO) Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                val asked = steps.filter { it != Step.HELLO }
                val idx = asked.indexOfFirst { it.ordinal >= step.ordinal }.let { if (it < 0) asked.size - 1 else it }
                val frac by animateFloatAsState((idx + 1f) / asked.size, spring(stiffness = 260f), label = "progress")
                Column(Modifier.weight(1f).padding(end = 20.dp)) {
                    Text(
                        "${idx + 1} di ${asked.size}", style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(cs.surfaceContainerHighest)) {
                        Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(cs.primary, cs.tertiary))))
                    }
                }
                when (step) {
                    Step.DONE -> Button(onClick = { vm.finishWelcome() }, modifier = Modifier.height(48.dp)) { Text("Vai alla Home", fontSize = 16.sp) }
                    else -> Button(onClick = { next() }, modifier = Modifier.height(48.dp)) { Text("Avanti", fontSize = 16.sp) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
//  Pagine
// ---------------------------------------------------------------------

@Composable
private fun Headline(big: String, small: String) {
    Spacer(Modifier.height(12.dp))
    Text(big, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, lineHeight = 42.sp, letterSpacing = (-0.5).sp)
    Spacer(Modifier.height(10.dp))
    Text(small, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(28.dp))
}

@Composable
private fun Logo(size: Dp = 120.dp) {
    val cs = MaterialTheme.colorScheme
    val enter = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 260f))
    }
    val breath by androidx.compose.animation.core.rememberInfiniteTransition(label = "logo").animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(tween(2600, easing = Motion.Standard), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "breath"
    )
    val halo = cs.primary.copy(alpha = 0.30f)
    Box(
        Modifier
            .drawBehind {
                drawCircle(Brush.radialGradient(listOf(halo, Color.Transparent), center = center, radius = this.size.minDimension * 0.95f))
            }
            .padding(size * 0.12f)
            .graphicsLayer {
                val sc = enter.value * (1f + 0.035f * breath)
                scaleX = sc; scaleY = sc
                rotationZ = (1f - enter.value) * -12f
                alpha = enter.value.coerceIn(0f, 1f)
            }
            .size(size).clip(RoundedCornerShape(size * 0.3f))
            // come ic_launcher_background
            .background(Brush.linearGradient(listOf(Color(0xFF4C8DFF), Color(0xFF1546D8)))),
        contentAlignment = Alignment.Center
    ) {
        // la stessa icona dell'app: del disegno 108×108 si vedono i 72 centrali
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground), contentDescription = null,
            modifier = Modifier.requiredSize(size * 1.5f)
        )
    }
}

@Composable
private fun Hello(onStart: () -> Unit, onBackup: () -> Unit) {
    Spacer(Modifier.height(8.dp))
    Logo(104.dp)
    Spacer(Modifier.height(16.dp))
    Headline("Ciao!", "Benvenuto in MLauncher. Rispondi a qualche domanda e la Home sarà subito come piace a te.")
    Highlights()
    Spacer(Modifier.height(24.dp))
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Iniziamo", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
    Spacer(Modifier.height(6.dp))
    TextButton(onClick = onBackup) { Text("Ho già un backup di MLauncher") }
    Spacer(Modifier.height(12.dp))
}

private class Highlight(val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val text: String)

private val HIGHLIGHTS = listOf(
    Highlight(CatIcons.theme, "Temi su misura", "Liquid Glass, Fluent, Sensation e altri, con l'anteprima del tuo sfondo"),
    Highlight(CatIcons.wallpaper, "Sfondi creati da te", "Sagome, disegni, motivi e tinte unite, nei colori che vuoi"),
    Highlight(CatIcons.gestures, "Gesti e animazioni", "Tu scegli cosa fa ogni gesto; icone e pagine seguono il dito"),
    Highlight(CatIcons.lock, "App bloccate con l'impronta", "Proteggi le app che vuoi, senza permessi in più"),
)

/** Le novità in evidenza: quattro righe che entrano una dopo l'altra. */
@Composable
private fun Highlights() {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainerLow).padding(vertical = 8.dp)
    ) {
        Text(
            "In evidenza", style = MaterialTheme.typography.labelLarge, color = cs.primary,
            modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 4.dp)
        )
        HIGHLIGHTS.forEachIndexed { i, h ->
            val enter = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(120L + i * 90L)
                enter.animateTo(1f, tween(Motion.SHEET, easing = Motion.EmphasizedDecelerate))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 24.dp.toPx() }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(cs.primaryContainer),
                    contentAlignment = Alignment.Center
                ) { Icon(h.icon, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(h.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                    Text(h.text, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Due anteprime affiancate: si tocca quella preferita e la scelta si applica subito (si va avanti con "Avanti"). */
@Composable
private fun AB(
    leftSelected: Boolean,
    rightSelected: Boolean,
    leftLabel: String,
    rightLabel: String,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    left: @Composable BoxScope.() -> Unit,
    right: @Composable BoxScope.() -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        PickCard(leftSelected, leftLabel, Modifier.weight(1f), onLeft, left)
        PickCard(rightSelected, rightLabel, Modifier.weight(1f), onRight, right)
    }
}

@Composable
private fun PickCard(selected: Boolean, label: String, modifier: Modifier, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val bw by animateDpAsState(if (selected) 3.dp else 1.dp, label = "bw")
    val pop by animateFloatAsState(if (selected) 1.02f else 1f, spring(dampingRatio = 0.5f, stiffness = 400f), label = "pop")
    Column(modifier.graphicsLayer { scaleX = pop; scaleY = pop }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.52f)
                .clip(RoundedCornerShape(26.dp))
                .background(if (selected) cs.primary.copy(alpha = 0.08f) else cs.surfaceContainerLow)
                .border(bw, if (selected) cs.primary else cs.outlineVariant, RoundedCornerShape(26.dp))
                .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
                .padding(6.dp)
        ) {
            content()
            if (selected) Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape).background(cs.primary),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Check, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(18.dp)) }
        }
        Text(
            label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) cs.primary else cs.onSurface,
            modifier = Modifier.padding(top = 10.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PickTheme(vm: LauncherViewModel) {
    val s = vm.settings
    Headline("Chiaro o scuro?", "Più sotto scegli il tema, che cambia l'aspetto di tutto.")
    AB(
        s.theme == "light", s.theme == "dark", "Chiaro", "Scuro",
        { vm.setSetting("theme", "light") }, { vm.setSetting("theme", "dark") },
        { MiniPhone(mini(vm, false)) },
        { MiniPhone(mini(vm, true)) }
    )
    Spacer(Modifier.height(16.dp))
    FilterChip(
        selected = s.theme == "auto",
        onClick = { vm.setSetting("theme", "auto") },
        label = { Text("Segui il telefono (automatico)") }
    )
    Label("Il tema")
    Text(
        "Aspetto di dock, cartelle e widget, forma delle icone e interruttori, tutto insieme. Ogni dettaglio si cambia poi in Impostazioni \u2192 Tema e Personalizza tema.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = 12.dp)
    )
    // le schede hanno già il loro margine laterale: qui si annulla quello del benvenuto
    Box(Modifier.fillMaxWidth().padding(horizontal = 0.dp)) {
        ThemeCards(s.launcherTheme, s, previewHeight = 120.dp, vm = vm) { vm.applyLauncherTheme(it.key) }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun PickColors(vm: LauncherViewModel) {
    val s = vm.settings
    val cs = MaterialTheme.colorScheme
    Headline("I tuoi colori", "Gli stessi colori di Android, quelli del tuo sfondo oppure un colore fisso.")
    when (s.launcherTheme) {
        "fluent" -> ThemeNote("Con Fluent il colore dà una tinta leggera a pannelli e menu; l'accento va solo su icone e simboli.")
        "sensation" -> ThemeNote("\u00abDal tema\u00bb è il verde lime dei telefoni HTC.")
    }
    Box(Modifier.fillMaxWidth(0.5f).aspectRatio(0.52f).clip(RoundedCornerShape(26.dp)).border(1.dp, cs.outlineVariant, RoundedCornerShape(26.dp)).padding(6.dp)) {
        MiniPhone(mini(vm, isDarkPreview(s.theme)))
    }
    Spacer(Modifier.height(20.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        accentsFor(s.launcherTheme).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (k, l) ->
                    val on = s.accent == k
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { vm.setSetting("accent", k) }
                            .background(if (on) cs.primaryContainer else Color.Transparent).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AccentPreview(k)
                            if (on) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text(l, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Dove stanno le app; con «tutte in Home» si sceglie qui anche se raggrupparle in cartelle. */
@Composable
private fun PickMode(vm: LauncherViewModel) {
    val s = vm.settings
    val dark = isDarkPreview(s.theme)
    Headline("Dove vuoi le app?", "In un cassetto che si apre scorrendo in su, oppure tutte sulla Home.")
    AB(
        s.homeMode == "drawer", s.homeMode == "all", "Home e cassetto", "Tutte in Home",
        { if (s.homeMode != "drawer") vm.setSetting("homeMode", "drawer") },
        { if (s.homeMode != "all" && s.launcherTheme != "sensation") vm.setSetting("homeMode", "all") },
        { MiniPhone(mini(vm, dark).copy(allApps = false, folders = false)) },
        { MiniPhone(mini(vm, dark).copy(allApps = true, folders = s.autoFolders)) }
    )
    if (s.homeMode != "all") return
    Spacer(Modifier.height(16.dp))
    ToggleRow("Cartelle intelligenti", "Le app si raggruppano da sole in cartelle", s.autoFolders) { vm.setSetting("autoFolders", it) }
    if (s.autoFolders) {
        Label("Raggruppa per")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("genre_plus" to "Genere", "color" to "Colore", "letter" to "Lettera").forEach { (k, l) ->
                FilterChip(selected = s.smartMode == k, onClick = { vm.setSetting("smartMode", k) }, label = { Text(l) })
            }
        }
    }
}

/** Nota sotto il titolo quando il tema scelto cambia il senso della domanda. */
@Composable
private fun ThemeNote(t: String) {
    Text(
        t,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 0.dp, bottom = 16.dp)
    )
}

@Composable
private fun Label(t: String) {
    Text(
        t,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun PickIcons(vm: LauncherViewModel) {
    val s = vm.settings
    val cs = MaterialTheme.colorScheme
    val dark = isDarkPreview(s.theme)
    Headline("Icone e griglia", "Quante icone, di che forma e quanto grandi.")
    Label("Griglia")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // con Sensation la barra a tre tasti è più alta: una riga in meno
        val grids = if (s.launcherTheme == "sensation") listOf(Triple(4, 4, "4 × 4"), Triple(4, 5, "4 × 5"), Triple(5, 5, "5 × 5"))
        else listOf(Triple(4, 5, "4 × 5"), Triple(4, 6, "4 × 6"), Triple(5, 6, "5 × 6"))
        grids.forEach { (c, r, l) ->
            PickCard(s.cols == c && s.rows == r, l, Modifier.weight(1f), {
                if (s.cols != c) vm.setSetting("cols", c)
                if (s.rows != r) vm.setSetting("rows", r)
            }) { MiniPhone(mini(vm, dark).copy(cols = c, rows = r, allApps = true, folders = false)) }
        }
    }
    Label("Forma")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        // la forma scelta dal tema (es. il biscotto di Material 3 Expressive) resta tra le scelte
        val base = listOf("original" to "Originale", "ios" to "iOS", "circle" to "Cerchio", "square" to "Quadrato")
        (if (base.none { it.first == s.iconShape }) listOf(s.iconShape to "Del tema") + base else base).forEach { (k, l) ->
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).clickable { vm.setSetting("iconShape", k) }
                    .background(if (s.iconShape == k) cs.primaryContainer else Color.Transparent).padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ShapePreview(k, 34.dp)
                Text(l, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
    Label("Grandezza")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0.9f to "Piccole", 1f to "Normali", 1.1f to "Grandi").forEach { (v, l) ->
            FilterChip(
                selected = kotlin.math.abs(s.iconScale - v) < 0.03f,
                onClick = { vm.setSetting("iconScale", v) },
                label = { Text(l) },
                modifier = Modifier.weight(1f)
            )
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerHigh)
            .clickable { vm.setSetting("showLabels", !s.showLabels) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Mostra i nomi delle app", Modifier.weight(1f))
        MLSwitch(checked = s.showLabels, onCheckedChange = { vm.setSetting("showLabels", it) })
    }
}

@Composable
private fun PickDock(vm: LauncherViewModel) {
    val s = vm.settings
    val cs = MaterialTheme.colorScheme
    val dark = isDarkPreview(s.theme)
    Headline("La dock", "La forma della dock e l'indicatore delle pagine. Il materiale lo decide il tema scelto prima.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("float" to "Fluttuante", "bar" to "Barra", "tiles" to "Tessere").forEach { (k, l) ->
            PickCard(s.dockForm == k, l, Modifier.weight(1f), { vm.setSetting("dockForm", k) }) {
                MiniPhone(mini(vm, dark).copy(dockForm = k))
            }
        }
    }
    Label("Indicatore di pagina")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("pill" to "Allungato", "dots" to "Puntini", "lines" to "Linee", "ios" to "iOS 27", "worm" to "Ovale", "number" to "Numero")
            .chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (k, l) ->
                        val on = s.pageIndicator == k
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { vm.setSetting("pageIndicator", k) }
                                .background(if (on) cs.primaryContainer else cs.surfaceContainerHigh)
                                .border(if (on) 2.dp else 0.dp, if (on) cs.primary else Color.Transparent, RoundedCornerShape(16.dp))
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            IndicatorPreview(k)
                            Text(l, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
    }
    Text(
        "L'aspetto dei singoli elementi (dock, cartelle, widget\u2026) si cambia in Impostazioni \u2192 Personalizza tema",
        color = cs.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 14.dp)
    )
}

@Composable
private fun Done(vm: LauncherViewModel, host: Host) {
    var city by remember { mutableStateOf(false) }
    if (city) CityPickerDialog(vm, host) { city = false }
    Spacer(Modifier.height(24.dp))
    Logo(88.dp)
    Spacer(Modifier.height(20.dp))
    Headline("Tutto pronto!", "Ultimo passo: imposta MLauncher come Home. Il resto è facoltativo.")
    Label("Da attivare")
    SetupRow(
        "Home predefinita", "Serve per usare MLauncher con il tasto Home e i gesti",
        vm.isDefaultHome, "Imposta", main = true
    ) { host.requestHomeRole() }
    SetupRow(
        "Backup automatico", "Ogni settimana in una cartella a scelta (cambi frequenza nelle impostazioni)",
        vm.settings.autoBackup && vm.settings.backupDir.isNotEmpty(), "Attiva"
    ) { host.pickBackupFolder() }
    SetupRow(
        "Badge delle notifiche", "Un puntino sulle app che hanno notifiche. Richiede l'accesso alle notifiche",
        vm.listenerEnabled && vm.settings.badges != "off", "Attiva"
    ) {
        // il permesso da solo non basta: di serie i badge sono spenti
        if (vm.settings.badges == "off") vm.setSetting("badges", "dot")
        if (!vm.listenerEnabled) host.openListenerSettings()
    }
    SetupRow(
        "Meteo", "Posizione approssimativa o una città a scelta",
        vm.weatherReady, "Scegli"
    ) { city = true }
    Label("Comodità")
    ToggleRow("Scuoti per riordinare", "In modifica, scuoti il telefono per compattare la pagina", vm.settings.shakeTidy) {
        vm.setSetting("shakeTidy", it)
    }
    ToggleRow("Blocca la Home", "Icone e widget non si spostano per sbaglio (sblocchi dall'anteprima pagine)", vm.settings.lockHome) {
        vm.setSetting("lockHome", it)
    }
    Label("Come si usa")
    // come si usa la Home
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val st = vm.settings
            listOfNotNull(
                when {
                    st.launcherTheme == "sensation" -> "Tutte le app: tocca la freccia in su nella barra. Tieni premuto il tasto centrale per cambiarne l'app"
                    st.homeMode == "drawer" -> "Tutte le app: scorri verso l'alto dalla Home"
                    else -> null
                },
                if (st.minusOn) "Pagina dei feed: scorri verso destra dalla prima pagina" else null,
                "Pizzica la Home con due dita: anteprima pagine con sfondi, widget, nuove pagine e pagina principale",
                "Tieni premuto uno spazio vuoto per spostare icone e widget",
                "In modifica tocca un widget per ridimensionarlo dai pallini sui lati",
                "Nelle impostazioni c'è la ricerca: scrivi cosa vuoi cambiare (es. griglia, sfondo, icone)"
            ).forEach {
                Text("•  " + it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
    Label("Le tue scelte")
    Summary(vm)
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun PickWallpaper(vm: LauncherViewModel, host: Host) {
    val s = vm.settings
    val cs = MaterialTheme.colorScheme
    val dark = isDarkPreview(s.theme)
    Headline("Il tuo sfondo", "Una tua foto da ritagliare e ritoccare con filtri ed effetti, uno sfondo incluso oppure uno creato da te.")
    Box(Modifier.fillMaxWidth(0.5f).aspectRatio(0.52f).clip(RoundedCornerShape(26.dp)).border(1.dp, cs.outlineVariant, RoundedCornerShape(26.dp)).padding(6.dp)) {
        MiniPhone(mini(vm, dark))
    }
    run {
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf<Pair<String, () -> Unit>>(
                "Galleria" to { host.pickWallpaperImage() },
                "Da Android" to { vm.importSystemWallpaper() },
                "Ritocca" to { vm.editCurrentWallpaper() }
            ).forEach { (l, action) ->
                OutlinedButton(
                    onClick = action, modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                ) { Text(l, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // crea il tuo
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { vm.newMyWall() }) {
                Box(
                    Modifier.size(52.dp, 104.dp).clip(RoundedCornerShape(12.dp)).background(cs.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) { Text("+", color = cs.onSecondaryContainer, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                Text("Crea", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            }
            vm.myWalls.forEach { g ->
                val thumb = remember(g) { genWall(g, 90, 180).asImageBitmap() }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp).clickable { vm.applyMyWall(g) }) {
                    androidx.compose.foundation.Image(
                        thumb, contentDescription = g.name,
                        modifier = Modifier.size(52.dp, 104.dp).clip(RoundedCornerShape(12.dp)).border(2.dp, cs.primary, RoundedCornerShape(12.dp))
                    )
                    Text(g.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
            }
            BuiltinWallThumbs(vm, width = 52.dp, corner = 12.dp)
        }
        Text(
            "Tieni premuto uno sfondo incluso per cambiarne colori e stile",
            color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)
        )
        if (vm.wallBusy) Text("Preparo lo sfondo…", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun ToggleRow(title: String, why: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerHigh)
            .clickable { onChange(!checked) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(why, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        MLSwitch(checked = checked, onCheckedChange = onChange)
    }
}

/** Pagina dei feed: sì o no; se sì, il nome per il saluto e lo stile del contenitore. */
@Composable
private fun PickMinus(vm: LauncherViewModel, host: Host) {
    val s = vm.settings
    Headline("Pagina dei feed", "Scorri verso destra dalla prima pagina: un saluto, la ricerca e i tuoi widget preferiti.")
    AB(
        s.minusOn, !s.minusOn, "S\u00ec, la voglio", "No, grazie",
        { vm.setSetting("minusOn", true) }, { vm.setSetting("minusOn", false) },
        { MiniMinus(vm, true) },
        { MiniMinus(vm, false) }
    )
    if (s.minusOn) {
        Label("Come ti chiami?")
        var t by remember { mutableStateOf(s.minusName.ifEmpty { vm.autoName ?: "" }) }
        androidx.compose.material3.OutlinedTextField(
            value = t,
            onValueChange = { t = it; vm.setSetting("minusName", it.trim()) },
            singleLine = true,
            placeholder = { Text("Il tuo nome") },
            supportingText = { Text("Per il saluto: \u201cBuongiorno, ${t.trim().ifEmpty { "\u2026" }}\u201d") },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        )
        // se il telefono ha un nome proprietario, lo scrivo nel campo
        LaunchedEffect(vm.autoName) {
            val a = vm.autoName
            if (a != null && t.isBlank()) { t = a; vm.setSetting("minusName", a) }
        }
    }
}

/** Anteprima della pagina dei feed (o della Home senza) per la scelta nel benvenuto. */
@Composable
private fun BoxScope.MiniMinus(vm: LauncherViewModel, on: Boolean) {
    val cs = MaterialTheme.colorScheme
    val wall = if (vm.customWallActive) vm.wallBitmap else null
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(cs.primary.copy(alpha = 0.55f), cs.tertiary.copy(alpha = 0.45f))))) {
        if (wall != null) androidx.compose.foundation.Image(
            wall, contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(if (on) 8.dp else 0.dp)
        )
        if (on) {
            Box(Modifier.fillMaxSize().background(cs.surface.copy(alpha = 0.35f)))
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.height(10.dp))
                Text("Buongiorno", color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Box(Modifier.fillMaxWidth(0.6f).height(5.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.35f)))
                Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(cs.surfaceContainerHigh))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.surfaceContainer.copy(alpha = 0.85f)).padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(9.dp)).background(cs.primaryContainer))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(9.dp)).background(cs.tertiaryContainer))
                        Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(9.dp)).background(cs.secondaryContainer))
                    }
                    Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(9.dp)).background(cs.surfaceContainerHighest))
                }
            }
        } else {
            // Home normale: solo icone
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.height(30.dp))
                repeat(3) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(4) { Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.85f))) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupRow(title: String, why: String, done: Boolean, action: String, main: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerHigh).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(why, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        if (done) Icon(Icons.Default.Check, contentDescription = "Fatto", tint = cs.primary)
        else if (main) Button(onClick = onClick) { Text(action) }
        else OutlinedButton(onClick = onClick) { Text(action) }
    }
}

@Composable
private fun isDarkPreview(theme: String): Boolean = when (theme) {
    "dark" -> true
    "light" -> false
    else -> androidx.compose.foundation.isSystemInDarkTheme()
}

// ---------------------------------------------------------------------
//  Telefono in miniatura per le anteprime
// ---------------------------------------------------------------------

private val iconColors = listOf(
    Color(0xFFEA4335), Color(0xFF34A853), Color(0xFF4285F4), Color(0xFFFBBC05),
    Color(0xFF9C27B0), Color(0xFF00ACC1), Color(0xFFFF7043), Color(0xFF5C6BC0),
    Color(0xFF26A69A), Color(0xFFEC407A), Color(0xFF8D6E63), Color(0xFF7CB342)
)

/** Cosa mostra il telefono in miniatura. */
private data class Mini(
    val dark: Boolean,
    val allApps: Boolean,
    val dock: String,
    val dockForm: String,
    val glass: Boolean,
    val folders: Boolean,
    val cols: Int,
    val rows: Int,
    val shape: String,
    val scale: Float,
    val labels: Boolean,
    val indicator: String,
    val wall: androidx.compose.ui.graphics.ImageBitmap? = null
)

/** Miniatura con le scelte fatte finora. */
private fun mini(s: LauncherSettings, dark: Boolean) = Mini(
    dark = dark,
    allApps = s.homeMode == "all",
    dock = s.matOf("dock").style,
    dockForm = s.dockForm,
    glass = s.matOf("dock").glass,
    folders = s.autoFolders && s.homeMode == "all",
    cols = s.colsOf(false),
    rows = s.rowsOf(false),
    shape = s.iconShape,
    scale = s.iconScale,
    labels = s.showLabels,
    indicator = s.pageIndicator
)

/** Come [mini], con l'immagine dello sfondo di MLauncher se c'è. */
private fun mini(vm: LauncherViewModel, dark: Boolean) = mini(vm.settings, dark).copy(wall = if (vm.customWallActive) vm.wallBitmap else null)

@Composable
private fun BoxScope.MiniPhone(m: Mini) {
    val cs = MaterialTheme.colorScheme
    val dark = m.dark
    val wall = if (dark) Brush.verticalGradient(listOf(Color(0xFF0E1A2B), Color(0xFF1B2F4A), Color(0xFF0A1220)))
    else Brush.verticalGradient(listOf(Color(0xFFDDE8F7), Color(0xFFB9D0EE), Color(0xFFE9EEF6)))
    val widgetBg = if (dark) Color(0xFF2A3346) else Color(0xFFF7F9FD)
    val widgetFg = if (dark) Color.White else Color(0xFF1B1F27)
    val iconSz = (if (m.cols >= 5) 10.dp else 13.dp) * m.scale
    val iconShape = expressiveShape(m.shape) ?: when (m.shape) {
        "circle" -> CircleShape
        "square" -> RoundedCornerShape(iconSz * 0.2f)
        "ios" -> IosShape
        else -> RoundedCornerShape(iconSz * 0.32f)
    }
    if (m.wall != null) androidx.compose.foundation.Image(
        m.wall, contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = Modifier.matchParentSize().clip(RoundedCornerShape(20.dp))
    )
    Column(
        Modifier.matchParentSize().clip(RoundedCornerShape(20.dp)).then(if (m.wall == null) Modifier.background(wall) else Modifier).padding(top = 8.dp)
    ) {
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
        Text("10:08", fontSize = 7.sp, color = widgetFg.copy(alpha = 0.8f))
        Spacer(Modifier.height(5.dp))
        // barra di ricerca e widget
        Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(widgetBg.copy(alpha = 0.85f)))
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(8.dp)).background(cs.primaryContainer),
                contentAlignment = Alignment.Center
            ) { Text("10:08", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer) }
            Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(8.dp)).background(cs.tertiaryContainer)) {
                Box(Modifier.align(Alignment.Center).size(11.dp).clip(CircleShape).background(Color(0xFFFFC107)))
            }
        }
        Spacer(Modifier.height(6.dp))
        val rows = if (m.allApps) (m.rows - 2).coerceAtLeast(2) else 1
        if (!m.allApps) Spacer(Modifier.weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(if (m.labels) 3.dp else 5.dp)) {
            repeat(rows) { r ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    repeat(m.cols) { c ->
                        val i = r * m.cols + c
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (m.folders && (i == 0 || i == m.cols + 1 || i == 2 * m.cols + 2)) MiniFolder(widgetBg, i, iconSz)
                            else Box(Modifier.size(iconSz).clip(iconShape).background(iconColors[i % iconColors.size]))
                            if (m.labels) Box(Modifier.padding(top = 1.5.dp).size(iconSz * 0.8f, 1.5.dp).clip(CircleShape).background(widgetFg.copy(alpha = 0.55f)))
                        }
                    }
                }
            }
        }
        if (m.allApps) Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(5.dp))
        // indicatore (con tutte le app) o linguetta del cassetto
        Box(Modifier.fillMaxWidth().height(8.dp), contentAlignment = Alignment.Center) {
            if (!m.allApps) Box(Modifier.size(16.dp, 3.dp).clip(CircleShape).background(widgetFg.copy(alpha = 0.6f)))
            else MiniIndicator(m.indicator, widgetFg)
        }
        Spacer(Modifier.height(5.dp))
        }
        // dock: barra da bordo a bordo, tessere (una per icona) o fluttuante
        val bar = m.dockForm == "bar"
        val tiles = m.dockForm == "tiles"
        val shape = when {
            bar -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
            tiles -> RoundedCornerShape(6.dp)
            else -> RoundedCornerShape(12.dp)
        }
        val dockMod = when (m.dock) {
            "pill" -> Modifier.clip(shape).background(if (dark) Color(0xFF2B3140) else Color(0xFFF3F5F9))
            "fluent" -> Modifier.clip(shape).background(fluentBase(dark).copy(alpha = 0.9f)).border(1.dp, fluentOutline(dark), shape)
            "sense" -> Modifier.senseLook(shape)
            "none" -> Modifier
            "liquid" -> Modifier.clip(shape).background(Color.White.copy(alpha = 0.14f))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.White.copy(alpha = 0.15f))))
                .border(1.5.dp, Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = 0.1f), Color.White.copy(alpha = 0.7f))), shape)
            else -> Modifier.clip(shape).background(Color.White.copy(alpha = 0.22f))
        }.let {
            if (m.glass && m.dock != "none" && m.dock != "liquid")
                it.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)))
                    .border(1.dp, Color.White.copy(alpha = 0.75f), shape)
            else it
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(start = if (bar) 0.dp else 8.dp, end = if (bar) 0.dp else 8.dp, bottom = if (bar) 0.dp else 8.dp)
                .then(if (tiles) Modifier else dockMod)
                .padding(top = if (tiles) 0.dp else 6.dp, bottom = if (tiles) 0.dp else if (bar) 10.dp else 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            repeat(4) {
                Box(if (tiles) dockMod.padding(3.dp) else Modifier) {
                    Box(Modifier.size(iconSz).clip(iconShape).background(iconColors[(it * 3 + 1) % iconColors.size]))
                }
            }
        }
    }
}

@Composable
private fun MiniIndicator(key: String, fg: Color) {
    when (key) {
        "none" -> {}
        "number" -> Text("1 / 3", fontSize = 6.sp, color = fg)
        "ios" -> Box(Modifier.clip(CircleShape).background(fg.copy(alpha = 0.25f)).padding(horizontal = 5.dp, vertical = 1.dp)) {
            Text("Cerca", fontSize = 5.sp, color = fg)
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i ->
                val on = i == 0
                val w = when (key) {
                    "pill" -> if (on) 8.dp else 3.dp
                    "lines" -> 7.dp
                    "worm" -> if (on) 6.dp else 3.dp
                    "progress" -> 7.dp
                    else -> 3.dp
                }
                Box(Modifier.size(w, if (key == "lines") 1.5.dp else 3.dp).clip(CircleShape).background(fg.copy(alpha = if (on) 0.95f else 0.4f)))
            }
        }
    }
}

@Composable
private fun MiniFolder(bg: Color, seed: Int, size: Dp) {
    Column(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(bg.copy(alpha = 0.7f)).padding(size * 0.15f),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        repeat(2) { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(2) { c -> Box(Modifier.size(size * 0.27f).clip(CircleShape).background(iconColors[(seed + r * 2 + c) % iconColors.size])) }
            }
        }
    }
}

/** Riepilogo delle scelte fatte nel benvenuto. */
@Composable
private fun Summary(vm: LauncherViewModel) {
    val s = vm.settings
    val cs = MaterialTheme.colorScheme
    val rows = listOf(
        "Modalità" to when (s.theme) { "light" -> "Chiaro"; "dark" -> "Scuro"; else -> "Automatico" },
        "Tema" to (LauncherThemes.of(s.launcherTheme)?.title ?: "Personale"),
        "Colori" to (accentsFor(s.launcherTheme).firstOrNull { it.first == s.accent }?.second ?: ""),
        "App" to (if (s.homeMode == "all") "Tutte in Home" + (if (s.autoFolders) ", cartelle intelligenti" else "") else "Home e cassetto"),
        "Griglia" to "${s.colsOf(false)} × ${s.rowsOf(false)}",
        "Dock" to (if (s.launcherTheme == "sensation") "Barra a tre tasti" else when (s.dockForm) { "bar" -> "Barra"; "tiles" -> "Tessere"; else -> "Fluttuante" }),
        "Pagina dei feed" to (if (s.minusOn) "Attiva" else "Spenta"),
        "Ritorno alla Home" to (RETURN_ANIMS.firstOrNull { it.first == s.returnAnim }?.second?.substringBefore(" (") ?: "")
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerHigh).padding(16.dp)) {
        rows.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(k, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(v, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Animazioni: ritorno alla Home (con anteprima che si ripete) ed effetto di cambio pagina. */
@Composable
private fun PickAnim(vm: LauncherViewModel) {
    val s = vm.settings
    val cs = MaterialTheme.colorScheme
    val dark = isDarkPreview(s.theme)
    Headline("Animazioni", "Come riappare la Home quando chiudi un'app o sblocchi il telefono.")
    // anteprima: ripete l'animazione scelta
    val loop by androidx.compose.animation.core.rememberInfiniteTransition(label = "ret").animateFloat(
        0f, 1.6f,
        androidx.compose.animation.core.infiniteRepeatable(tween(1800, easing = androidx.compose.animation.core.LinearEasing)),
        label = "p"
    )
    Box(
        Modifier.fillMaxWidth(0.5f).aspectRatio(0.52f).clip(RoundedCornerShape(26.dp))
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(26.dp)).padding(6.dp)
    ) {
        Box(Modifier.matchParentSize().graphicsLayer {
            val p = loop.coerceIn(0f, 1f)
            val e = Motion.EmphasizedDecelerate.transform(p)
            when (s.returnAnim) {
                "settle" -> { val sc = 1.07f - 0.07f * e; scaleX = sc; scaleY = sc; alpha = 0.35f + 0.65f * e }
                "approach" -> { val sc = 0.86f + 0.14f * e; scaleX = sc; scaleY = sc; alpha = e }
                "fade" -> alpha = p
                "cascade_down" -> { translationY = (1f - e) * -40f; alpha = e }
                "cascade_up" -> { translationY = (1f - e) * 40f; alpha = e }
                "wave" -> { val sc = 0.8f + 0.2f * e; scaleX = sc; scaleY = sc; alpha = e }
            }
        }) { MiniPhone(mini(vm, dark)) }
    }
    Spacer(Modifier.height(16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RETURN_ANIMS.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (k, l) ->
                    FilterChip(
                        selected = s.returnAnim == k,
                        onClick = { vm.setSetting("returnAnim", k) },
                        label = { Text(l.substringBefore(" ("), maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    listOf(
        Triple("Quando torni da un'app", s.returnOnApp, "returnOnApp"),
        Triple("Quando sblocchi il telefono", s.returnOnUnlock, "returnOnUnlock"),
        Triple("Rimbalzo dell'icona dell'app chiusa", s.returnBounce, "returnBounce")
    ).forEach { (l, v, k) ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHigh)
                .clickable { vm.setSetting(k, !v) }.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(l, Modifier.weight(1f))
            MLSwitch(checked = v, onCheckedChange = { vm.setSetting(k, it) })
        }
    }
}
