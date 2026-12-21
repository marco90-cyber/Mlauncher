package com.marco.mlauncher

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.alpha
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.composed
import androidx.compose.foundation.indication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// =====================================================================
//  Cartella aperta
// =====================================================================

@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class)
@Composable
fun FolderOverlay(vm: LauncherViewModel, host: Host) {
    val id = vm.openFolderId
    val folder = vm.items.firstOrNull { it is FolderItem && it.folderId == id } as? FolderItem
    // cartella appena toccata: si prepara nascosta prima dell'apertura
    val preId = vm.folderPreload
    val pre = if (folder == null && preId != null) vm.items.firstOrNull { it is FolderItem && it.folderId == preId } as? FolderItem else null
    LaunchedEffect(preId, folder != null) {
        if (folder != null) vm.folderPreload = null
        else if (preId != null) {
            // toccata ma non aperta (pressione lunga, trascinamento…): dopo un attimo la preparazione si toglie
            kotlinx.coroutines.delay(1200)
            if (vm.openFolderId != preId) vm.folderPreload = null
        }
    }
    var last by remember { mutableStateOf<FolderItem?>(null) }
    if (folder != null) last = folder
    val shown = folder ?: pre ?: last
    val s = vm.settings
    val dur = (240 * s.animFactor).toInt()
    val ctx = LocalContext.current

    // animazione come in Lawnchair (FolderAnimationManager): 200 ms, curva standard Material,
    // la cartella cresce dall'icona. Un solo valore di avanzamento letto solo in fase di disegno.
    val prog = remember { androidx.compose.animation.core.Animatable(0f) }
    val opening = folder != null
    LaunchedEffect(opening) {
        prog.animateTo(
            if (opening) 1f else 0f,
            tween(
                ((if (opening) Motion.FOLDER else Motion.FOLDER_CLOSE) * s.animFactor).toInt(),
                easing = Motion.Standard
            )
        )
    }
    // letto in composizione solo come sì/no: la cartella non si ricompone a ogni fotogramma dell'animazione
    val animating by remember { androidx.compose.runtime.derivedStateOf { prog.value > 0.001f } }
    run {
        // resta viva anche mentre le icone tirate fuori vengono portate sulla Home (il dito è ancora qui)
        val handoffHere = shown != null && vm.drawerDrag?.fromFolder == shown.folderId
        if (shown != null && (folder != null || animating || handoffHere || pre != null)) {
            var name by remember(shown.folderId) { mutableStateOf(shown.name) }
            // un contenitore per ogni cartella: passando da una cartella all'altra senza chiudere (la nuova si prepara
            // mentre la vecchia si chiude) l'uscita della prima deve usare il SUO nome, non quello della seconda
            val nameRef = remember(shown.folderId) { arrayOf(shown.name) }
            nameRef[0] = name
            val folderId = shown.folderId
            DisposableEffect(folderId) {
                onDispose { vm.renameFolder(folderId, nameRef[0]) }
            }
            val focusManager = LocalFocusManager.current
            val haptic = LocalHapticFeedback.current
            val cellRects = remember(folderId) { mutableStateMapOf<String, Rect>() }
            var cardRect by remember(folderId) { mutableStateOf(Rect.Zero) }
            var dragApp by remember(folderId) { mutableStateOf<String?>(null) }
            var dragPos by remember(folderId) { mutableStateOf(Offset.Zero) }
            var menuApp by remember(folderId) { mutableStateOf<String?>(null) }
            // più icone insieme: mentre ne trascini una, tocca le altre con un secondo dito
            val picked = remember(folderId) { mutableStateListOf<String>() }
            var outside by remember(folderId) { mutableStateOf(false) }
            var handedOff by remember(folderId) { mutableStateOf(false) }
            var handedApp by remember(folderId) { mutableStateOf<String?>(null) }
            val view = androidx.compose.ui.platform.LocalView.current
            // fuori dalla cartella per 400 ms (Launcher3 ON_EXIT_CLOSE_DELAY): si chiude e le icone passano sulla Home
            LaunchedEffect(outside, dragApp) {
                val main = dragApp
                if (outside && main != null && !handedOff) {
                    kotlinx.coroutines.delay(400)
                    vm.startFolderDrag(folderId, main, picked.toList(), dragPos)
                    if (vm.drawerDrag != null) {
                        handedOff = true
                        handedApp = main
                        dragApp = null
                        Haptics.tick(view)
                    }
                }
            }
            var menuRect by remember(folderId) { mutableStateOf(Rect.Zero) }
            // dove starà la cartella aperta (posizione finale, non quella dell'animazione): serve per
            // sapere che sfondo c'è dietro e scegliere un testo leggibile
            var toneRect by remember(folderId) { mutableStateOf<Rect?>(null) }
            // solo preparata (non aperta): resta fuori dallo schermo, non copre la Home né prende tocchi
            val onlyPrepared = folder == null && !animating && !handoffHere
            Box(
                Modifier
                    .fillMaxSize()
                    .offset { if (onlyPrepared) IntOffset(0, 100_000) else IntOffset.Zero }
                    .drawBehind { drawRect(Color.Black.copy(alpha = (if (s.folderPos == "center") 0.30f else 0.18f) * prog.value)) }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { vm.openFolderId = null }
            ) {
                val dens = LocalDensity.current
                val conf = LocalConfiguration.current
                val anchor = vm.folderAnchor
                val cols = s.folderCols
                val big = s.folderSize == "large"
                // icone grandi come quelle della Home: se le ingrandisci lì, crescono anche qui
                val folderIcon = vm.homeIconDp().dp
                val colW = maxOf(72.dp, folderIcon + 22.dp)
                val cardW = if (big) (conf.screenWidthDp - 32).dp else minOf(colW * cols + 24.dp, (conf.screenWidthDp - 32).dp)
                val m = with(dens) { 16.dp.toPx() }
                // margini sicuri: mai sotto la barra di stato, la barra di navigazione o il foro della fotocamera
                val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                val safeTop = bars.getTop(dens) + with(dens) { 12.dp.toPx() }
                val safeBottom = bars.getBottom(dens) + with(dens) { 12.dp.toPx() }
                val safeLeft = maxOf(m, bars.getLeft(dens, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat() + m)
                val safeRight = maxOf(m, bars.getRight(dens, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat() + m)
                val hasAnchor = anchor != Rect.Zero
                val centered = s.folderPos == "center" || !hasAnchor
                // zona dell'icona della cartella sulla Home: da qui nasce il riquadro (come in Lawnchair)
                val iconRegion = if (hasAnchor) folderIconRegion(anchor) else Rect.Zero
                val folderIconPx = with(dens) { folderIcon.toPx() }
                val padPx = with(dens) { 8.dp.toPx() }
                Box(
                    Modifier.layout { measurable, c ->
                        val pl = measurable.measure(c.copy(minWidth = 0, minHeight = 0))
                        val sw = c.maxWidth.toFloat()
                        val sh = c.maxHeight.toFloat()
                        val cx = if (centered) sw / 2f else anchor.center.x
                        val cardX = (cx - pl.width / 2f).coerceIn(safeLeft, maxOf(safeLeft, sw - pl.width - safeRight))
                        val y = when {
                            centered -> safeTop + (sh - safeTop - safeBottom - pl.height) / 2f
                            else -> anchor.bottom + m * 0.75f - pl.height
                        }.coerceIn(safeTop, maxOf(safeTop, sh - pl.height - safeBottom))
                        val tr = Rect(cardX, y, cardX + pl.width, y + pl.height)
                        if (toneRect != tr) toneRect = tr
                        layout(c.maxWidth, c.maxHeight) { pl.place(cardX.roundToInt(), y.roundToInt()) }
                    }
                ) {
                // la cartella aperta ha lo stesso materiale di menu e pulsanti
                val dockSpec = vm.settings.matOf("menus").let { m -> if (m.plain) null else DockLookSpec(m.style, m.opacity, m.glass, m.corner) }
                val followDock = dockSpec != null && dockSpec.style != "none" && dockSpec.style != "tiles"
                val csF = MaterialTheme.colorScheme
                // sfondo vero dietro la cartella, con il velo scuro che la accompagna
                val behind = overColor(Color.Black, 0.18f, backdropTone(toneRect))
                val liquidF = dockSpec != null && followDock && dockSpec.style == "liquid"
                // vetro liquido: testo scuro solo se dietro è chiaro (il velo del vetro si adegua)
                val liquidDark = liquidF && bestTextOn(overColor(Color.White, 0.12f, behind)) != Color.White
                val fgColor = if (dockSpec != null && followDock) {
                    val st = if (dockSpec.style == "bar") "pill" else dockSpec.style
                    val base = when (st) {
                        "fluent" -> fluentBase(fluentDark())
                        "sense" -> SENSE_BASE
                        "pill" -> csF.surfaceContainer
                        else -> Color.White
                    }
                    if (st == "liquid") (if (liquidDark) Color(0xFF15171C) else Color.White)
                    else folderTextColor(st, dockSpec.opacity, dockSpec.glass, base, csF.surfaceContainerHigh, behind)
                } else csF.onSurface
                androidx.compose.runtime.CompositionLocalProvider(LocalGlassDarkText provides liquidDark) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = if (followDock) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                    shadowElevation = if (followDock) 0.dp else 12.dp,
                    modifier = Modifier
                        .width(cardW)
                        // prima di vetro e sfondo: così anche lo sfondo della cartella si rimpicciolisce e svanisce
                        .graphicsLayer {
                            val p = prog.value
                            alpha = minOf(1f, p * 4f)
                            val tr = toneRect
                            // mentre le icone passano sulla Home la cartella svanisce senza ritagliarsi:
                            // se cambiasse forma, le coordinate del dito (lette dentro la cartella) si sballerebbero
                            if (centered && !handedOff) {
                                // cartella al centro: dissolvenza e zoom leggero, senza partire dall'icona
                                val sc = mixF(0.88f, 1f, p)
                                scaleX = sc
                                scaleY = sc
                                clip = false
                            } else if (handedOff || tr == null || p >= 0.999f) {
                                clip = false
                            } else {
                                // apertura a ritaglio come FolderAnimationManager: il riquadro parte dalle misure
                                // dell'icona e si allarga fino alla cartella, con gli angoli che cambiano
                                val r0 = if (hasAnchor) Rect(
                                    iconRegion.left - tr.left, iconRegion.top - tr.top,
                                    iconRegion.right - tr.left, iconRegion.bottom - tr.top
                                ) else Rect(size.width * 0.4f, size.height * 0.4f, size.width * 0.6f, size.height * 0.6f)
                                val rect = Rect(
                                    mixF(r0.left, 0f, p), mixF(r0.top, 0f, p),
                                    mixF(r0.right, size.width, p), mixF(r0.bottom, size.height, p)
                                )
                                clip = true
                                shape = RevealShape(rect, mixF(minOf(r0.width, r0.height) * 0.3f, 28.dp.toPx(), p))
                            }
                        }
                        .then(
                            if (dockSpec != null && followDock)
                                // base opaca sotto il vetro: la cartella resta leggibile anche con la dock molto trasparente
                                Modifier
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (dockSpec.style == "liquid") 0f else 0.72f))
                                    .dockLook(
                                        if (dockSpec.style == "bar") "pill" else dockSpec.style,
                                        maxOf(dockSpec.opacity, 40), dockSpec.glass, 28.dp
                                    )
                            else Modifier
                        )
                        .onGloballyPositioned { cardRect = it.boundsInRoot() }
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Column(Modifier.padding(12.dp)) {
                        val fCols = s.folderCols
                        val isLandF = LocalConfiguration.current.orientation ==
                            android.content.res.Configuration.ORIENTATION_LANDSCAPE
                        val perPage = fCols * (if (isLandF) 2 else 3)
                        val ids = shown.appIds
                        val pageN = maxOf(1, (ids.size + perPage - 1) / perPage)
                        val fPager = androidx.compose.foundation.pager.rememberPagerState { pageN }
                        val cell: @Composable (String) -> Unit = { appId ->
                            run {
                                val app = vm.apps[appId]
                                if (app != null) {
                                    val b = remember { BoundsHolder() }
                                    val curId by rememberUpdatedState(appId)
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .alpha(if (dragApp == appId || handedApp == appId) 0f else if (appId in picked) 0.45f else 1f)
                                            .onGloballyPositioned {
                                                b.window = it.boundsInWindow()
                                                b.root = it.positionInRoot()
                                                b.w = it.size.width.toFloat()
                                                cellRects[appId] = it.boundsInRoot()
                                            }
                                            // icone che volano: partono dalla loro posizione nell'anteprima della cartella
                                            // e arrivano al loro posto (e al contrario in chiusura), come in Lawnchair
                                            .graphicsLayer {
                                                val p = if (handedOff) 1f else prog.value
                                                if (centered || p >= 0.999f || b.w <= 1f) return@graphicsLayer
                                                val iconTop = padPx + folderIconPx / 2f
                                                val cx = b.root.x + b.w / 2f
                                                val cy = b.root.y + iconTop
                                                val idx = ids.indexOf(appId)
                                                val preview = hasAnchor && idx in 0..8 && idx < perPage
                                                val slotX: Float
                                                val slotY: Float
                                                val slotScale: Float
                                                if (preview) {
                                                    slotX = iconRegion.left + iconRegion.width * (0.14f + 0.36f * (idx % 3))
                                                    slotY = iconRegion.top + iconRegion.height * (0.14f + 0.36f * (idx / 3))
                                                    slotScale = iconRegion.width * 0.24f / folderIconPx
                                                } else {
                                                    slotX = if (hasAnchor) iconRegion.center.x else cx
                                                    slotY = if (hasAnchor) iconRegion.center.y else cy
                                                    slotScale = 0.2f
                                                    alpha = p
                                                }
                                                val t = 1f - p
                                                transformOrigin = TransformOrigin(0.5f, iconTop / size.height)
                                                translationX = (slotX - cx) * t
                                                translationY = (slotY - cy) * t
                                                val sc = mixF(slotScale, 1f, p)
                                                scaleX = sc
                                                scaleY = sc
                                            }
                                            .clip(RoundedCornerShape(16.dp))
                                            .pointerInput(appId) {
                                                detectTapGestures(onTap = {
                                                    val dragging = dragApp
                                                    if (dragging != null && dragging != curId) {
                                                        // secondo dito: aggiunge o toglie questa icona dal gruppo trascinato
                                                        if (curId in picked) picked.remove(curId) else picked.add(curId)
                                                        Haptics.tick(view)
                                                    } else if (dragging == null && !handedOff) {
                                                        vm.openFolderId = null
                                                        host.launch(app, b.window)
                                                    }
                                                })
                                            }
                                            .pointerInput(appId) {
                                                var started = false
                                                var lpPos = Offset.Zero
                                                val slop = viewConfiguration.touchSlop
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { pos ->
                                                        if (Haptics.pressOn) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        lpPos = pos
                                                        started = false
                                                    },
                                                    onDrag = { ch, _ ->
                                                        if (!started && (ch.position - lpPos).getDistance() > slop) {
                                                            started = true
                                                            dragApp = curId
                                                        }
                                                        if (started) {
                                                            dragPos = b.root + ch.position
                                                            outside = cardRect != Rect.Zero && !cardRect.contains(dragPos)
                                                            if (handedOff) vm.drawerDrag?.pos = dragPos
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        if (handedOff) {
                                                            // il rilascio lo gestisce la Home
                                                            vm.endDrawerDrag()
                                                            handedOff = false
                                                            handedApp = null
                                                            outside = false
                                                            picked.clear()
                                                        } else if (started) {
                                                            val pos = dragPos
                                                            val moving = curId
                                                            dragApp = null
                                                            if (cardRect.contains(pos)) {
                                                                val target = cellRects.entries
                                                                    .firstOrNull { it.value.contains(pos) }?.key
                                                                val list = vm.items
                                                                    .firstOrNull { it is FolderItem && it.folderId == folderId }
                                                                    .let { (it as? FolderItem)?.appIds ?: emptyList() }
                                                                val idx = if (target != null) list.indexOf(target) else list.size - 1
                                                                if (idx >= 0) vm.moveInFolder(folderId, moving, idx)
                                                            } else {
                                                                // lasciata fuori prima che la cartella si chiudesse
                                                                vm.dropAppsAt(listOf(moving) + picked, null, 0, 0, folderId)
                                                                vm.openFolderId = null
                                                                Toast.makeText(ctx, if (picked.isEmpty()) "Spostata nella Home" else "Spostate nella Home", Toast.LENGTH_SHORT).show()
                                                            }
                                                            picked.clear()
                                                            outside = false
                                                        } else {
                                                            menuApp = curId
                                                            menuRect = b.window
                                                        }
                                                        started = false
                                                    },
                                                    onDragCancel = {
                                                        if (handedOff) vm.cancelDrawerDrag()
                                                        handedOff = false
                                                        handedApp = null
                                                        dragApp = null
                                                        started = false
                                                        outside = false
                                                        picked.clear()
                                                    }
                                                )
                                            }
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box {
                                            AppIcon(app, folderIcon, s.themedIcons)
                                            // lo stesso pallino della Home: dice quale app dentro la cartella ha le notifiche
                                            NotifBadge(BadgeStore.counts[app.pkg] ?: 0, s.badges, Modifier.align(Alignment.TopEnd))
                                        }
                                        Text(
                                            app.label,
                                            fontSize = if (s.folderSize == "large") 12.sp else 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = fgColor,
                                            modifier = Modifier
                                                // le etichette compaiono verso la fine dell'apertura e spariscono subito in chiusura
                                                .graphicsLayer { alpha = if (handedOff || centered) 1f else (prog.value * 1.6f - 0.6f).coerceIn(0f, 1f) }
                                                .padding(top = 4.dp, start = 2.dp, end = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        val rowH = folderIcon + (if (s.folderSize == "large") 46.dp else 38.dp)
                        Box(Modifier.fillMaxWidth().height(rowH * ((minOf(ids.size, perPage) + fCols - 1) / fCols))) {
                            androidx.compose.foundation.pager.HorizontalPager(
                                state = fPager,
                                flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                                    fPager, snapAnimationSpec = tween(Motion.PAGE_SNAP, easing = Motion.Standard)
                                ),
                                modifier = Modifier.fillMaxSize()
                            ) { pg ->
                                val slice = ids.drop(pg * perPage).take(perPage)
                                Column(Modifier.fillMaxSize()) {
                                    slice.chunked(fCols).forEach { rowIds ->
                                        Row(Modifier.fillMaxWidth().height(rowH)) {
                                            rowIds.forEach { id -> Box(Modifier.weight(1f)) { cell(id) } }
                                            repeat(fCols - rowIds.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                // nome in dissolvenza come Lawnchair: in apertura compare dopo i primi 32 ms,
                                // in chiusura sparisce nei primi 32 ms
                                .graphicsLayer {
                                    val p = prog.value
                                    alpha = if (handedOff || centered) 1f
                                    else if (opening) ((p - 0.16f) / 0.84f).coerceIn(0f, 1f)
                                    else ((p - 0.84f) / 0.16f).coerceIn(0f, 1f)
                                }
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // il nome si modifica solo tenendolo premuto (così un tocco non apre la tastiera)
                            var editingName by remember(folderId) { mutableStateOf(false) }
                            val nameStyle = TextStyle(
                                fontSize = if (s.folderSize == "large") 24.sp else 20.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Start,
                                color = fgColor
                            )
                            if (!editingName) {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .pointerInput(folderId) {
                                            detectTapGestures(onLongPress = {
                                                if (!vm.blockedByLock()) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    editingName = true
                                                }
                                            })
                                        }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(name, style = nameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                                var tfv by remember {
                                    mutableStateOf(
                                        androidx.compose.ui.text.input.TextFieldValue(
                                            name, androidx.compose.ui.text.TextRange(0, name.length)
                                        )
                                    )
                                }
                                var hadFocus by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) { focus.requestFocus() }
                                TextField(
                                    value = tfv,
                                    onValueChange = { tfv = it; name = it.text },
                                    singleLine = true,
                                    textStyle = nameStyle,
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = fgColor.copy(alpha = 0.6f),
                                        unfocusedIndicatorColor = Color.Transparent
                                    ),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        vm.renameFolder(folderId, name)
                                        focusManager.clearFocus()
                                        editingName = false
                                    }),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(focus)
                                        .onFocusChanged { f ->
                                            if (f.isFocused) hadFocus = true
                                            else if (hadFocus) {
                                                vm.renameFolder(folderId, name)
                                                editingName = false
                                            }
                                        }
                                )
                            }
                            if (pageN > 1) {
                                Row(Modifier.padding(end = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    repeat(pageN) { d ->
                                        Box(
                                            Modifier.size(8.dp).clip(CircleShape).background(
                                                if (d == fPager.currentPage) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                            )
                                        )
                                    }
                                }
                            }
                            // ⋮ con le opzioni della cartella (come Nova)
                            var folderMenu by remember(folderId) { mutableStateOf(false) }
                            val fItem = vm.items.firstOrNull { it is FolderItem && it.folderId == folderId } as? FolderItem
                            Box {
                                IconButton(onClick = { folderMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Opzioni della cartella", tint = fgColor)
                                }
                                DropdownMenu(expanded = folderMenu, onDismissRequest = { folderMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Rinomina") },
                                        leadingIcon = { Icon(Icons.Default.Create, null) },
                                        onClick = { folderMenu = false; if (!vm.blockedByLock()) editingName = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Ordina A-Z") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.List, null) },
                                        onClick = { folderMenu = false; vm.sortFolder(folderId) }
                                    )
                                    if (fItem != null) DropdownMenuItem(
                                        text = { Text(if (fItem.big) "Riduci" else "Ingrandisci (2x2)") },
                                        leadingIcon = { Icon(Icons.Default.Add, null) },
                                        onClick = { folderMenu = false; vm.setFolderBig(folderId, !fItem.big) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Elimina cartella", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { folderMenu = false; vm.openFolderId = null; vm.dissolveFolder(folderId) }
                                    )
                                }
                            }
                        }
                    }
                }
                }
                }
            }
            val da = dragApp?.let { vm.apps[it] }
            if (da != null) {
                val sz = with(androidx.compose.ui.platform.LocalDensity.current) { vm.homeIconDp().dp.toPx() }
                Box(
                    Modifier
                        .offset { IntOffset((dragPos.x - sz / 2f).roundToInt(), (dragPos.y - sz / 2f).roundToInt()) }
                        .size(vm.homeIconDp().dp)
                ) {
                    picked.take(3).mapNotNull { vm.apps[it] }.forEachIndexed { i, a ->
                        Box(Modifier.offset((6 * (i + 1)).dp, (6 * (i + 1)).dp).alpha(0.85f)) { AppIcon(a, vm.homeIconDp().dp, s.themedIcons) }
                    }
                    AppIcon(da, vm.homeIconDp().dp, s.themedIcons)
                    if (picked.isNotEmpty()) Box(
                        Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) { Text("${picked.size + 1}", color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
            val ma = menuApp?.let { vm.apps[it] }
            if (ma != null) {
                QuickMenu(AppItem(ma.id, -2, 0, 0), menuRect, vm, host) { menuApp = null }
            }
        }
    }
}

// =====================================================================
//  Cassetto app / ricerca
// =====================================================================

@Composable
fun AppsOverlay(vm: LauncherViewModel, host: Host) {
    val s = vm.settings
    val visible = vm.overlay == Overlay.DRAWER
    var query by remember { mutableStateOf("") }
    LaunchedEffect(visible) { if (!visible) query = "" }
    // Il cassetto viene preparato in anticipo (poco dopo l'avvio, a Home ferma) e poi resta pronto:
    // aprirlo non deve più costruire tutte le icone nel primo fotogramma.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(vm.loaded) {
        if (vm.loaded && !ready) {
            delay(2500)
            ready = true
        }
    }
    val prog = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(visible) {
        try {
            prog.animateTo(
                if (visible) 1f else 0f,
                tween(
                    ((if (visible) Motion.ALL_APPS_OPEN else Motion.ALL_APPS_CLOSE) * s.animFactor).toInt().coerceAtLeast(1),
                    easing = if (visible) Motion.EmphasizedDecelerate else Motion.EmphasizedAccelerate
                )
            )
        } finally {
            // animazione interrotta (app aperta, Home lasciata…): il cassetto chiuso non deve restare a metà
            if (!visible) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { prog.snapTo(0f) }
        }
    }
    val idle by remember { androidx.compose.runtime.derivedStateOf { prog.value == 0f } }
    val visibleRef = rememberUpdatedState(visible)
    if (!ready && !visible && idle) return
    // mentre un'icona viene portata sulla Home il cassetto sparisce ma resta vivo (il dito è ancora suo)
    var dragHidden by remember { mutableStateOf(false) }
    LaunchedEffect(vm.drawerDrag) { if (vm.drawerDrag != null) dragHidden = true }
    LaunchedEffect(visible) { if (visible) dragHidden = false }
    val a by androidx.compose.animation.core.animateFloatAsState(
        if (dragHidden) 0f else 1f,
        tween(Motion.FADE, easing = Motion.Standard),
        label = "drawerDrag"
    )
    Box(
        Modifier
            .fillMaxSize()
            // chiuso: resta pronto ma fuori dallo schermo (non si disegna e non prende tocchi)
            // chiuso (e non in animazione): fuori dallo schermo, così non copre mai la Home né prende i suoi tocchi
            .offset { if (!visibleRef.value && (!prog.isRunning || prog.value < 0.02f)) IntOffset(0, 100_000) else IntOffset.Zero }
            .graphicsLayer {
                val p = prog.value
                alpha = (p * 1.6f).coerceIn(0f, 1f) * a
                val sc = 0.92f + 0.08f * p
                scaleX = sc
                scaleY = sc
                translationY = (1f - p) * size.height / 3f
            }
    ) {
        DrawerContent(vm, host, query, active = visible) { query = it }
    }
}

/**
 * Tocco = apri, pressione lunga = menu, pressione lunga e trascina = porta l'icona sulla Home
 * (come Launcher3: il menu si chiude appena il dito si muove).
 */
private fun Modifier.drawerGestures(
    app: AppEntry,
    vm: LauncherViewModel,
    bounds: BoundsHolder,
    onTap: () -> Unit,
    onMenu: (Boolean) -> Unit
): Modifier = composed {
    val view = androidx.compose.ui.platform.LocalView.current
    val tap by rememberUpdatedState(onTap)
    val menu by rememberUpdatedState(onMenu)
    // effetto onda al tocco, come un normale pulsante
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    indication(interaction, androidx.compose.foundation.LocalIndication.current).pointerInput(app.id) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val press = androidx.compose.foundation.interaction.PressInteraction.Press(down.position)
            interaction.tryEmit(press)
            fun release() = interaction.tryEmit(androidx.compose.foundation.interaction.PressInteraction.Release(press))
            fun cancel() = interaction.tryEmit(androidx.compose.foundation.interaction.PressInteraction.Cancel(press))
            val slop = viewConfiguration.touchSlop
            var up = false
            var moved = false
            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (!up && !moved) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull { it.id == down.id }
                    if (c == null || !c.pressed) up = c != null
                    else if (c.isConsumed || (c.position - down.position).getDistance() > slop) moved = true
                    if (c == null) moved = true
                }
            }
            if (up) {
                release()
                tap()
                return@awaitEachGesture
            }
            if (moved) {
                cancel()
                return@awaitEachGesture
            }
            Haptics.press(view)
            menu(true)
            var dragging = false
            var released = false
            while (true) {
                val ev = awaitPointerEvent()
                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) {
                    // il rilascio va consumato: altrimenti il tocco "sul vuoto" della ricerca (che chiude
                    // la ricerca e torna alla Home) lo vede come un tocco e chiude dopo la pressione lunga
                    c.consume()
                    released = true
                    break
                }
                c.consume()
                val rootPos = bounds.root + c.position
                if (!dragging && (c.position - down.position).getDistance() > slop * 1.5f) {
                    dragging = true
                    cancel()
                    menu(false)
                    vm.startDrawerDrag(app.id, rootPos)
                }
                if (dragging) vm.drawerDrag?.pos = rootPos
            }
            if (dragging) {
                if (released) vm.endDrawerDrag() else vm.cancelDrawerDrag()
            } else {
                release()
            }
        }
    }
}

private fun letterOf(label: String): Char {
    val c = label.firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

@Composable
private fun DrawerContent(vm: LauncherViewModel, host: Host, query: String, active: Boolean = true, onQuery: (String) -> Unit) {
    val s = vm.settings
    val cs = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = if (s.drRemember) vm.drawerScroll else 0
    )
    // il cassetto resta pronto anche da chiuso: la posizione si ricorda alla chiusura
    LaunchedEffect(active) {
        if (!active) vm.drawerScroll = gridState.firstVisibleItemIndex
        else if (!s.drRemember && gridState.firstVisibleItemIndex != 0) gridState.scrollToItem(0)
    }
    val scope = rememberCoroutineScope()
    val searchOnly = s.homeMode == "all"
    val list = remember(query, vm.sortedApps, vm.hidden.toList(), s.drSort) {
        val base = when (s.drSort) {
            "name_desc" -> vm.sortedApps.reversed()
            "usage" -> vm.sortedApps.sortedByDescending { vm.useCount(it.id) }
            "recent" -> vm.sortedApps.sortedByDescending { vm.installTime(it.pkg) }
            else -> vm.sortedApps
        }
        val visible = base.filter { it.id !in vm.hidden }
        if (query.isBlank()) visible
        else AppSearch.filter(visible, query.trim())
    }
    // Schede per categoria: le categorie si calcolano fuori dal thread principale (leggono gli elenchi
    // del Play Store e interrogano il sistema), una volta per elenco di app.
    var tab by remember { mutableStateOf("") }
    val tabsOn = s.drTabs && !searchOnly
    val cats by androidx.compose.runtime.produceState<Map<String, String>>(emptyMap(), vm.sortedApps, tabsOn) {
        value = if (!tabsOn) emptyMap()
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { vm.drawerCategories(vm.sortedApps) }
    }
    val tabNames = remember(cats, list) {
        if (cats.isEmpty()) emptyList()
        else list.groupingBy { cats[it.id] ?: DRAWER_OTHER }.eachCount().entries
            .sortedWith(compareBy<Map.Entry<String, Int>>({ it.key == DRAWER_OTHER }, { -it.value }, { it.key }))
            .map { it.key }
    }
    // scheda sparita (app disinstallate, schede spente): si torna a «Tutte»
    LaunchedEffect(tabNames) { if (tab.isNotEmpty() && tab !in tabNames) tab = "" }
    LaunchedEffect(active) { if (!active && !s.drRemember) tab = "" }
    val shown = remember(list, tab, cats) {
        if (tab.isEmpty() || cats.isEmpty()) list else list.filter { (cats[it.id] ?: DRAWER_OTHER) == tab }
    }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val wantFocus = searchOnly || vm.searchFocus
        vm.searchFocus = false
        if (wantFocus) {
            delay(150)
            try {
                focus.requestFocus()
            } catch (e: Exception) {
                // campo non ancora pronto
            }
        }
    }
    val bgColor = when (s.drBg) {
        "tonal" -> cs.primaryContainer
        "dark" -> Color.Black
        "neutral" -> cs.surfaceContainerHighest
        "custom" -> drawerCustomColor(s)
        else -> cs.surface
    }
    val minusLook = searchOnly && vm.searchMinusLook
    // cassetto con il materiale scelto in Stile (sopra la Home sfocata)
    val dm = s.matOf("drawer")
    val matDrawer = !minusLook && !dm.plain
    // come la pagina dei feed: velo del colore del tema sopra la Home sfocata, abbastanza coprente
    // perché i testi del tema si leggano anche con il tema scuro su uno sfondo chiaro (o il contrario)
    val searchVeil = if (minusLook) readableVeilAlpha(cs.onSurface, cs.surface, vm.searchDimEff / 100f) else 0f
    val surfaceColor = when {
        minusLook -> cs.surface.copy(alpha = searchVeil)
        matDrawer -> {
            val (base, a0) = when (dm.style) {
                "fluent" -> fluentBase(fluentDark()) to FLUENT_ALPHA
                "sense" -> SENSE_BASE to SENSE_ALPHA
                "pill" -> cs.surfaceContainer to 0.85f
                else -> Color.White to 0.22f
            }
            base.copy(alpha = (a0 * dm.opacity / 60f).coerceIn(0.12f, 1f))
        }
        else -> bgColor.copy(alpha = s.drOpacity / 100f)
    }
    // colore dei testi: quello del tema se si legge sul colore risultante (pannello sopra lo sfondo vero),
    // altrimenti chiaro o scuro, quello con più contrasto
    val wallBehind = backdropTone()
    val panel = overColor(surfaceColor.copy(alpha = 1f), surfaceColor.alpha, wallBehind)
    val fgTheme = when {
        minusLook -> cs.onSurface
        s.drBg == "dark" && !matDrawer -> Color.White
        s.drBg == "tonal" && !matDrawer -> cs.onPrimaryContainer
        else -> cs.onSurface
    }
    val fg = if (minusLook || contrastOf(fgTheme, panel) >= 4.5) fgTheme else bestTextOn(panel)
    val focusMgr = androidx.compose.ui.platform.LocalFocusManager.current
    androidx.compose.runtime.CompositionLocalProvider(LocalPanelBg provides panel) {
    Surface(Modifier.fillMaxSize(), color = surfaceColor, contentColor = fg) {
        Column(
            Modifier
                .fillMaxSize()
                // ricerca: un tocco dove non c'è niente riporta alla Home, sulla stessa pagina
                .then(
                    if (searchOnly) Modifier.pointerInput(Unit) {
                        detectTapGestures {
                            focusMgr.clearFocus(force = true)
                            vm.overlay = Overlay.NONE
                        }
                    } else Modifier
                )
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                .imePadding()
        ) {
            // Mentre il cassetto si chiude (es. app appena aperta) il campo di testo viene tolto subito:
            // un campo ancora collegato alla tastiera durante l'animazione di uscita fa crashare Compose
            // (NullPointerException in LegacyCursorAnchorInfoController).
            if (minusLook) Text(
                "Cerca",
                color = onPanel(cs.onSurface),
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 2.dp)
            )
            val pillBg = minusLook || s.drSearchBg
            if ((s.drSearchBar || searchOnly) && !active) Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .heightIn(min = 58.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(if (pillBg) cs.surfaceContainerHigh.copy(alpha = 0.92f) else Color.Transparent)
            ) {
                Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = cs.onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                    Text(query.ifEmpty { "Cerca app e altro" }, fontSize = 17.sp, color = cs.onSurfaceVariant, maxLines = 1)
                }
            } else if (s.drSearchBar || searchOnly) TextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(fontSize = 17.sp),
                placeholder = { Text("Cerca app e altro", fontSize = 17.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancella")
                        }
                    }
                },
                shape = RoundedCornerShape(32.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = if (pillBg) cs.surfaceContainerHigh.copy(alpha = 0.92f) else Color.Transparent,
                    unfocusedContainerColor = if (pillBg) cs.surfaceContainerHigh.copy(alpha = 0.92f) else Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    list.firstOrNull()?.let {
                        vm.overlay = Overlay.NONE
                        vm.recordSearch(it.id)
                        host.launch(it, null)
                    }
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .heightIn(min = 58.dp)
                    .focusRequester(focus)
            )
            if (query.isNotBlank()) {
                SearchResults(Modifier.weight(1f), list, query, vm, host, minusLook)
            } else if (searchOnly) {
                if (s.searchSuggest) SearchSuggestions(Modifier.weight(1f), vm, host, minusLook) else EmptySearch(Modifier.weight(1f))
            }
            val showGrid = !searchOnly && query.isBlank()
            if (showGrid) {
                if (tabNames.size > 1) DrawerTabs(tabNames, tab, fg) { tab = it }
                val listMode = s.drLayout == "list"
                // le app suggerite stanno solo nella scheda «Tutte»
                val suggested = remember(list, s.drSuggest, vm.homeSignal, tab) {
                    if (!s.drSuggest || tab.isNotEmpty()) emptyList()
                    else list.filter { vm.useCount(it.id) > 0 }.sortedByDescending { vm.useCount(it.id) }.take(4)
                }
                if (s.drPaged && !listMode) {
                    if (suggested.isNotEmpty()) Box(Modifier.padding(horizontal = s.drIndent.dp)) { SuggestedRow(suggested, vm, host) }
                    DrawerPages(Modifier.weight(1f), shown, vm, host, fg, active, tab)
                } else Box(Modifier.weight(1f)) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (listMode) 1 else s.drCols),
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = s.drIndent.dp, end = s.drIndent.dp + (if (s.drScrollbar) 30.dp else 0.dp),
                            top = 8.dp + s.drTop.dp, bottom = 8.dp
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (suggested.isNotEmpty()) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                                SuggestedRow(suggested, vm, host)
                            }
                        }
                        items(shown, key = { it.id }) { app -> DrawerApp(app, vm, host) }
                    }
                    if (!searchOnly && query.isBlank() && shown.isNotEmpty() && s.drScrollbar) {
                        DrawerScrollBar(shown, gridState, s.drSort.startsWith("name"))
                    }
                }
            }
        }
    }
}
}

/** Categoria delle app che non rientrano in nessun genere (schede del cassetto). */
const val DRAWER_OTHER = "Altro"

/** Colore personale dello sfondo del cassetto (tinta, saturazione e luminosità scelte nelle impostazioni). */
internal fun drawerCustomColor(s: LauncherSettings): Color = Color.hsv(
    s.drBgHue.toFloat().coerceIn(0f, 360f),
    (s.drBgSat / 100f).coerceIn(0f, 1f),
    (s.drBgVal / 100f).coerceIn(0f, 1f)
)

/** Le 4 app più usate, in un riquadro in cima al cassetto. */
@Composable
private fun SuggestedRow(suggested: List<AppEntry>, vm: LauncherViewModel, host: Host) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            suggested.forEach { a -> Box(Modifier.weight(1f)) { DrawerApp(a, vm, host, forceGrid = true) } }
            repeat(4 - suggested.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Schede per categoria: «Tutte» e poi le categorie con più app; «Altro» in fondo. */
@Composable
private fun DrawerTabs(names: List<String>, current: String, fg: Color, onPick: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val view = androidx.compose.ui.platform.LocalView.current
    val all = remember(names) { listOf("") + names }
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    ) {
        listItems(all, key = { it }) { n ->
            val sel = n == current
            Text(
                if (n.isEmpty()) "Tutte" else n,
                fontSize = 14.sp,
                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                color = if (sel) cs.onPrimary else fg,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) cs.primary else fg.copy(alpha = 0.10f))
                    .clickable {
                        if (!sel) Haptics.tick(view)
                        onPick(n)
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

/**
 * Cassetto a pagine (come HyperOS): le app si sfogliano di lato. Le righe per pagina si ricavano
 * dall'altezza disponibile, così ogni pagina riempie lo schermo su qualunque telefono.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerPages(
    modifier: Modifier,
    list: List<AppEntry>,
    vm: LauncherViewModel,
    host: Host,
    fg: Color,
    active: Boolean,
    tab: String
) {
    val s = vm.settings
    val fontScale = LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val cols = s.drCols
        val lines = if (s.drTwoLine) 2 else 1
        val labelH = if (s.drLabels) (s.drLabelSize * 1.35f * lines * fontScale + 6f).dp else 0.dp
        val cellH = drawerIconDp(s, maxWidth.value.toInt(), true) + (16f * s.drRowH).dp + labelH
        val dotsH = 28.dp
        val rows = ((maxHeight - dotsH - s.drTop.dp) / cellH).toInt().coerceAtLeast(1)
        val per = cols * rows
        val pageN = ((list.size + per - 1) / per).coerceAtLeast(1)
        val pager = androidx.compose.foundation.pager.rememberPagerState { pageN }
        // cambio di scheda: si riparte dalla prima pagina
        LaunchedEffect(tab) { if (pager.currentPage != 0) pager.scrollToPage(0) }
        LaunchedEffect(active) { if (!active && !s.drRemember && pager.currentPage != 0) pager.scrollToPage(0) }
        Column(Modifier.fillMaxSize().padding(top = s.drTop.dp)) {
            androidx.compose.foundation.pager.HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { p ->
                Column(Modifier.fillMaxSize().padding(horizontal = s.drIndent.dp)) {
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            for (c in 0 until cols) {
                                val app = list.getOrNull(p * per + r * cols + c)
                                Box(Modifier.weight(1f)) {
                                    if (app != null) androidx.compose.runtime.key(app.id) { DrawerApp(app, vm, host, forceGrid = true) }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().height(dotsH),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pageN in 2..12) repeat(pageN) { i ->
                    val on = i == pager.currentPage
                    Box(
                        Modifier.padding(horizontal = 4.dp).size(if (on) 8.dp else 6.dp).clip(CircleShape)
                            .background(fg.copy(alpha = if (on) 0.9f else 0.3f))
                    )
                } else if (pageN > 12) {
                    Text("${pager.currentPage + 1} / $pageN", fontSize = 12.sp, color = fg.copy(alpha = 0.7f))
                }
            }
        }
    }
}

/** Barra laterale: indicatore di posizione, striscia A-Z con ingrandimento e bolla della lettera. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.DrawerScrollBar(
    list: List<AppEntry>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    byName: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val view = androidx.compose.ui.platform.LocalView.current
    val dens = LocalDensity.current
    val scope = rememberCoroutineScope()
    val letters = remember(list, byName) { if (byName) list.map { letterOf(it.label) }.distinct() else emptyList() }
    val firstIndex = remember(list, byName) {
        val m = LinkedHashMap<Char, Int>()
        if (byName) list.forEachIndexed { i, a -> m.getOrPut(letterOf(a.label)) { i } }
        m
    }
    var barH by remember { mutableIntStateOf(1) }
    var touchY by remember { mutableStateOf<Float?>(null) }
    var active by remember { mutableStateOf<Char?>(null) }
    var lastKey by remember { mutableIntStateOf(-1) }
    var show by remember { mutableStateOf(false) }
    val touching = touchY != null
    LaunchedEffect(gridState.isScrollInProgress, touching) {
        if (gridState.isScrollInProgress || touching) show = true
        else {
            delay(1500)
            show = false
        }
    }
    val thumbAlpha by androidx.compose.animation.core.animateFloatAsState(
        if (show) 1f else 0f, tween(200), label = "thumb"
    )
    // feedback tattile scorrendo la lista: un tick a ogni nuova lettera (o ogni 12 icone)
    LaunchedEffect(list, byName) {
        androidx.compose.runtime.snapshotFlow {
            val i = gridState.firstVisibleItemIndex
            if (byName) letterOf(list.getOrNull(i)?.label ?: "").code else i / 12
        }.drop(1).collect { if (touchY == null) Haptics.tick(view) }
    }
    val touch: (Float) -> Unit = { y ->
        val yy = y.coerceIn(0f, barH.toFloat())
        touchY = yy
        if (byName && letters.isNotEmpty()) {
            val idx = ((yy / barH) * letters.size).toInt().coerceIn(0, letters.size - 1)
            val l = letters[idx]
            if (l != active) {
                active = l
                Haptics.tick(view)
            }
            scope.launch { gridState.scrollToItem(firstIndex[l] ?: 0) }
        } else {
            val total = gridState.layoutInfo.totalItemsCount
            val target = ((yy / barH) * (total - 1)).toInt().coerceIn(0, maxOf(0, total - 1))
            if (target / 12 != lastKey) {
                lastKey = target / 12
                Haptics.tick(view)
            }
            scope.launch { gridState.scrollToItem(target) }
        }
    }
    val release: () -> Unit = {
        touchY = null
        active = null
    }
    // animazioni: la striscia si "accende" con una pillola dietro, la bolla entra con un piccolo rimbalzo
    val pillP by androidx.compose.animation.core.animateFloatAsState(if (touching) 1f else 0f, tween(180), label = "pill")
    val bubbleP by androidx.compose.animation.core.animateFloatAsState(
        if (touching && active != null) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 450f),
        label = "bubble"
    )
    var lastBubbleY by remember { mutableStateOf(0f) }
    var lastBubbleLetter by remember { mutableStateOf(' ') }
    if (touchY != null) lastBubbleY = touchY!!
    if (active != null) lastBubbleLetter = active!!
    val thumbH = 56.dp
    val thumbPx = with(dens) { thumbH.toPx() }
    val info = gridState.layoutInfo
    val denom = maxOf(1, info.totalItemsCount - info.visibleItemsInfo.size)
    val frac = (gridState.firstVisibleItemIndex.toFloat() / denom).coerceIn(0f, 1f)

    Box(
        Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(vertical = 12.dp)
            .width(30.dp)
            .onSizeChanged { barH = it.height.coerceAtLeast(1) }
            .background(cs.surfaceContainerHigh.copy(alpha = 0.85f * pillP), RoundedCornerShape(15.dp))
            .pointerInput(letters, byName) {
                detectTapGestures(onPress = { o ->
                    touch(o.y)
                    tryAwaitRelease()
                    release()
                })
            }
            .pointerInput(letters, byName) {
                detectVerticalDragGestures(
                    onDragStart = { o -> touch(o.y) },
                    onVerticalDrag = { c, _ -> touch(c.position.y) },
                    onDragEnd = release,
                    onDragCancel = release
                )
            }
    ) {
        // binario sottile sempre visibile: suggerisce che la lista scorre
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 3.dp).fillMaxHeight().width(2.dp)
                .clip(CircleShape).background(cs.onSurface.copy(alpha = 0.14f))
        )
        // maniglia di posizione
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, ((barH - thumbPx) * frac).toInt().coerceAtLeast(0)) }
                .padding(end = 1.dp)
                .width(if (touching) 7.dp else 5.dp)
                .height(thumbH)
                .clip(CircleShape)
                .background(cs.primary.copy(alpha = thumbAlpha))
        )
        if (byName && letters.isNotEmpty()) {
            Column(
                Modifier.align(Alignment.CenterStart).fillMaxHeight().width(20.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                letters.forEachIndexed { i, l ->
                    val ty = touchY
                    val center = (i + 0.5f) / letters.size * barH
                    val sc = if (ty == null) 1f else {
                        val d = (ty - center) / (barH.toFloat() / letters.size * 2.2f)
                        1f + 1.1f * kotlin.math.exp(-d * d)
                    }
                    Text(
                        l.toString(),
                        fontSize = 11.sp,
                        fontWeight = if (l == active) FontWeight.Bold else FontWeight.Medium,
                        color = cs.primary,
                        modifier = Modifier.graphicsLayer {
                            scaleX = sc
                            scaleY = sc
                            translationX = -(sc - 1f) * 26f
                        }
                    )
                }
            }
        }
    }
    // bolla grande con la lettera attuale, a sinistra del dito (entra con un rimbalzo, esce in dissolvenza)
    if (byName && bubbleP > 0.01f) {
        val bubble = 72.dp
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset {
                    IntOffset(
                        -(48.dp.roundToPx()),
                        (lastBubbleY + 12.dp.toPx() - bubble.toPx() / 2f).toInt().coerceAtLeast(0)
                    )
                }
                .size(bubble)
                .graphicsLayer {
                    val sc = 0.5f + 0.5f * bubbleP
                    scaleX = sc
                    scaleY = sc
                    alpha = bubbleP.coerceIn(0f, 1f)
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
                }
                .clip(RoundedCornerShape(topStart = 36.dp, bottomStart = 36.dp, topEnd = 36.dp, bottomEnd = 10.dp))
                .background(cs.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(lastBubbleLetter.toString(), fontSize = 38.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary)
        }
    }
}

/**
 * Dimensione dell'icona nel cassetto: quella scelta nelle impostazioni, ma mai più larga della cella
 * (con 6 colonne e icone al 200% uscirebbero dai bordi e si toccherebbero).
 */
internal fun drawerIconDp(s: LauncherSettings, screenWidthDp: Int, grid: Boolean): androidx.compose.ui.unit.Dp {
    val wanted = 52.dp * s.drIcon
    if (!grid) return wanted
    val side = s.drIndent * 2 + (if (s.drScrollbar && !s.drPaged) 30 else 0)
    val cell = (screenWidthDp - side) / s.drCols.coerceAtLeast(1)
    return minOf(wanted, (cell * 0.88f).dp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerApp(app: AppEntry, vm: LauncherViewModel, host: Host, forceGrid: Boolean = false) {
    val st = vm.settings
    val listMode = st.drLayout == "list" && !forceGrid
    var menu by remember { mutableStateOf(false) }
    val bounds = remember { BoundsHolder() }
    val ctx = LocalContext.current
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    bounds.window = it.boundsInWindow()
                    bounds.root = it.positionInRoot()
                }
                .clip(RoundedCornerShape(16.dp))
                .drawerGestures(app, vm, bounds, onTap = {
                    vm.overlay = Overlay.NONE
                    host.launch(app, bounds.window)
                }, onMenu = { menu = it })
                .padding(vertical = (8f * st.drRowH).dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val iconSz = drawerIconDp(st, LocalConfiguration.current.screenWidthDp, !listMode)
            if (listMode) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, iconSz * 0.8f, st.themedIcons)
                    Spacer(Modifier.width(16.dp))
                    Text(app.label, fontSize = (st.drLabelSize + 5).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Box {
                    AppIcon(app, iconSz, st.themedIcons)
                    // puntino "nuova": app installata da poco e mai aperta
                    if (st.newAppDot && app.id in vm.newApps) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                if (st.drLabels) {
                    Text(
                        app.label,
                        fontSize = st.drLabelSize.sp,
                        maxLines = if (st.drTwoLine) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
                    )
                }
            }
        }
        // il cassetto resta pronto anche da chiuso: alla chiusura il menu dell'app si chiude
        if (menu) LaunchedEffect(Unit) {
            androidx.compose.runtime.snapshotFlow { vm.overlay }.first { it != Overlay.DRAWER }
            menu = false
        }
        AppMenu(app, menu, { menu = false }, vm, host)
    }
}

// =====================================================================
//  Contenitore impostazioni
// =====================================================================

@Composable
fun SettingsOverlay(vm: LauncherViewModel, host: Host) {
    AnimatedVisibility(
        visible = vm.overlay == Overlay.SETTINGS,
        enter = slideInHorizontally(tween((Motion.SHEET * vm.settings.animFactor).toInt(), easing = Motion.EmphasizedDecelerate)) { it / 2 } +
            fadeIn(tween((Motion.SHEET * vm.settings.animFactor).toInt(), easing = Motion.StandardDecelerate)),
        exit = slideOutHorizontally(tween((Motion.SHEET * vm.settings.animFactor).toInt(), easing = Motion.EmphasizedAccelerate)) { it / 2 } +
            fadeOut(tween((Motion.SHEET * vm.settings.animFactor).toInt(), easing = Motion.StandardAccelerate))
    ) {
        SettingsScreen(vm, host)
    }
}


@Composable
private fun AppMenu(app: AppEntry, expanded: Boolean, onDismiss: () -> Unit, vm: LauncherViewModel, host: Host) {
    val ctx = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Aggiungi alla Home") },
            onClick = {
                onDismiss()
                if (vm.blockedByLock()) {
                    // avviso già mostrato
                } else if (vm.isOnHome(app.id)) {
                    Toast.makeText(ctx, "È già nella Home", Toast.LENGTH_SHORT).show()
                } else {
                    vm.addToHome(app.id)
                    Toast.makeText(ctx, "Aggiunta alla Home", Toast.LENGTH_SHORT).show()
                }
            }
        )
        DropdownMenuItem(
            text = { Text("Trova in Home") },
            onClick = {
                onDismiss()
                if (!vm.locateApp(app.id)) {
                    Toast.makeText(ctx, "Quest'app non è nella Home", Toast.LENGTH_SHORT).show()
                }
            }
        )
        DropdownMenuItem(
            text = { Text("Info app") },
            onClick = {
                onDismiss()
                host.appInfo(app)
            }
        )
        if (app.removable) {
            DropdownMenuItem(
                text = { Text("Disinstalla") },
                onClick = {
                    onDismiss()
                    vm.overlay = Overlay.NONE
                    host.uninstall(app)
                }
            )
        }
    }
}

private fun highlighted(label: String, query: String, color: Color): androidx.compose.ui.text.AnnotatedString {
    val q = query.trim()
    val i = if (q.isEmpty()) -1 else label.indexOf(q, ignoreCase = true)
    return androidx.compose.ui.text.buildAnnotatedString {
        if (i < 0) {
            append(label)
        } else {
            append(label.substring(0, i))
            pushStyle(androidx.compose.ui.text.SpanStyle(color = color, fontWeight = FontWeight.Bold))
            append(label.substring(i, i + q.length))
            pop()
            append(label.substring(i + q.length))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResultCard(app: AppEntry, query: String, vm: LauncherViewModel, host: Host, best: Boolean) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val bounds = remember { BoundsHolder() }
    val iconSize = if (best) 60.dp else 46.dp
    Box {
        Surface(
            shape = RoundedCornerShape(if (best) 28.dp else 22.dp),
            color = if (best) cs.primaryContainer else cs.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    bounds.window = it.boundsInWindow()
                    bounds.root = it.positionInRoot()
                }
                .drawerGestures(app, vm, bounds, onTap = {
                    vm.overlay = Overlay.NONE
                    vm.recordSearch(app.id)
                    host.launch(app, bounds.window)
                }, onMenu = { menu = it })
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = if (best) 16.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(app, iconSize, vm.settings.themedIcons)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        highlighted(app.label, query, if (best) cs.onPrimaryContainer else cs.primary),
                        color = if (best) cs.onPrimaryContainer else cs.onSurface,
                        style = if (best) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (best) {
                        Text(
                            "Tocca per aprire",
                            color = cs.onPrimaryContainer.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        // il cassetto resta pronto anche da chiuso: alla chiusura il menu dell'app si chiude
        if (menu) LaunchedEffect(Unit) {
            androidx.compose.runtime.snapshotFlow { vm.overlay }.first { it != Overlay.DRAWER }
            menu = false
        }
        AppMenu(app, menu, { menu = false }, vm, host)
    }
}

@Composable
private fun SearchResults(modifier: Modifier, list: List<AppEntry>, query: String, vm: LauncherViewModel, host: Host, minusLook: Boolean = false) {
    if (minusLook) {
        SearchResultsBoxed(modifier, list, query, vm, host)
        return
    }
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (list.isNotEmpty()) {
            item {
                Text(
                    "Migliore corrispondenza",
                    style = MaterialTheme.typography.labelLarge,
                    color = onPanel(cs.primary, 3.0),
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                )
            }
            item { ResultCard(list.first(), query, vm, host, true) }
            if (list.size > 1) {
                item {
                    Text(
                        "Altre app",
                        style = MaterialTheme.typography.labelLarge,
                        color = onPanel(cs.primary, 3.0),
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp)
                    )
                }
                listItems(list.drop(1), key = { it.id }) { app -> ResultCard(app, query, vm, host, false) }
            }
        } else {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Nessuna app trovata", style = MaterialTheme.typography.titleMedium, color = onPanel(cs.onSurface))
                    Text(
                        "Prova con un altro nome",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onPanel(cs.onSurfaceVariant)
                    )
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cs.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clickable {
                        vm.overlay = Overlay.NONE
                        host.webSearch(query.trim())
                    }
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = cs.onSecondaryContainer)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        "Cerca \u201c${query.trim()}\u201d sul web",
                        color = cs.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Ricerca vuota: le app che cerchi più spesso e quelle che usi di più,
 * così spesso non serve nemmeno scrivere.
 */
/** Risultati nello stile della pagina dei feed: ogni gruppo nel suo contenitore. */
@Composable
private fun SearchResultsBoxed(modifier: Modifier, list: List<AppEntry>, query: String, vm: LauncherViewModel, host: Host) {
    val cs = MaterialTheme.colorScheme
    @Composable
    fun label(t: String) = Text(
        t, style = MaterialTheme.typography.labelLarge, color = onPanel(cs.primary, 3.0),
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
    )
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (list.isNotEmpty()) {
            item(key = "best") {
                GlassContainer(vm) {
                    Column {
                        label("Migliore corrispondenza")
                        ResultCard(list.first(), query, vm, host, true)
                    }
                }
            }
            if (list.size > 1) item(key = "more") {
                GlassContainer(vm) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        label("Altre app")
                        list.drop(1).take(40).forEach { app -> androidx.compose.runtime.key(app.id) { ResultCard(app, query, vm, host, false) } }
                    }
                }
            }
        } else {
            item(key = "none") {
                GlassContainer(vm) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Nessuna app trovata", style = MaterialTheme.typography.titleMedium, color = onPanel(cs.onSurface))
                        Text("Prova con un altro nome", style = MaterialTheme.typography.bodyMedium, color = onPanel(cs.onSurfaceVariant))
                    }
                }
            }
        }
        item(key = "web") {
            GlassContainer(vm, pad = 4.dp) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .clickable { vm.overlay = Overlay.NONE; host.webSearch(query.trim()) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = onPanel(cs.primary, 3.0))
                    Spacer(Modifier.width(14.dp))
                    Text("Cerca \u201c${query.trim()}\u201d sul web", color = onPanel(cs.onSurface), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestions(modifier: Modifier, vm: LauncherViewModel, host: Host, minusLook: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val (searched, used) = remember(vm.sortedApps, vm.hidden.toList(), vm.homeSignal) {
        val visible = vm.sortedApps.filter { it.id !in vm.hidden }
        val s = visible.filter { vm.searchCount(it.id) > 0 }.sortedByDescending { vm.searchCount(it.id) }.take(8)
        val u = visible.filter { it !in s && vm.useCount(it.id) > 0 }.sortedByDescending { vm.useCount(it.id) }.take(8)
        s to u
    }
    if (searched.isEmpty() && used.isEmpty()) {
        EmptySearch(modifier)
        return
    }
    androidx.compose.foundation.lazy.LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf("Cercate spesso" to searched, "Più usate" to used).forEach { (title, apps) ->
            if (apps.isNotEmpty()) {
                item(key = title) {
                    Column {
                        Text(
                            title,
                            style = MaterialTheme.typography.labelLarge,
                            color = onPanel(cs.primary, 3.0),
                            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
                        )
                        val grid: @Composable () -> Unit = {
                            Column(Modifier.fillMaxWidth()) {
                                apps.chunked(4).forEach { row ->
                                    Row(Modifier.fillMaxWidth()) {
                                        row.forEach { a -> Box(Modifier.weight(1f)) { DrawerApp(a, vm, host, forceGrid = true) } }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                        // come la pagina dei feed: lo stesso contenitore dei widget
                        if (minusLook) GlassContainer(vm, pad = 8.dp, content = grid)
                        else Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.7f)) {
                            Box(Modifier.padding(8.dp)) { grid() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySearch(modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            tint = onPanel(cs.onSurfaceVariant, 3.0).copy(alpha = 0.4f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text("Cerca un'app", style = MaterialTheme.typography.titleMedium, color = onPanel(cs.onSurfaceVariant))
    }
}

private fun mixF(a: Float, b: Float, p: Float) = a + (b - a) * p

/** Ritaglio dell'apertura cartella: rettangolo arrotondato che cresce dall'icona alla cartella. */
private class RevealShape(val rect: Rect, val radius: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): androidx.compose.ui.graphics.Outline = androidx.compose.ui.graphics.Outline.Rounded(
        androidx.compose.ui.geometry.RoundRect(rect, androidx.compose.ui.geometry.CornerRadius(radius))
    )
}

/** Quadrato dell'icona della cartella dentro la sua cella sulla Home (l'icona sta in alto se sotto c'è il nome). */
private fun folderIconRegion(anchor: Rect): Rect {
    val side = minOf(anchor.width, anchor.height)
    val top = if (anchor.height > anchor.width * 1.15f) anchor.top else anchor.center.y - side / 2f
    return Rect(anchor.center.x - side / 2f, top, anchor.center.x + side / 2f, top + side)
}
