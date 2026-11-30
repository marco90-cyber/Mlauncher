package com.marco.mlauncher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Schermata "Pagine" (pressione lunga su "Cerca"): le pagine sono in colonna, si scelgono come
 * principale e si spostano su e giù. Non elimina nulla.
 */
@Composable
fun PagesManagerScreen(vm: LauncherViewModel) {
    val cs = MaterialTheme.colorScheme
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.activity.compose.BackHandler { vm.pagesScreen = false }
    Box(
        Modifier
            .fillMaxSize()
            .background(cs.background.copy(alpha = 0.97f))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pagine", color = cs.onBackground, fontSize = 32.sp, modifier = Modifier.weight(1f))
                Box(
                    Modifier.clip(CircleShape).background(cs.primary)
                        .clickable { vm.pagesScreen = false }
                        .padding(horizontal = 22.dp, vertical = 10.dp)
                ) { Text("Fatto", color = cs.onPrimary, fontSize = 16.sp) }
            }
            Text(
                "Scegli la pagina in cui si apre la Home e riordina le pagine con le frecce.",
                color = cs.onSurfaceVariant,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp)
            )
            val n = vm.pageCount
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(List(n) { it }) { _, p ->
                    val isHome = vm.homePageIdx == p
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(cs.surfaceContainer)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PagePreview(vm, p, Modifier.width(96.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Pagina ${p + 1}", color = cs.onSurface, fontSize = 18.sp)
                            Text(
                                if (isHome) "Pagina principale" else if (vm.pageEmpty(p)) "Vuota" else "",
                                color = cs.onSurfaceVariant, fontSize = 13.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoundBtn(Icons.Default.Home, on = isHome, enabled = true) {
                                if (!isHome) { vm.setHomePage(p); Haptics.confirm(view) }
                            }
                            RoundBtn(Icons.Default.KeyboardArrowUp, on = false, enabled = p > 0) {
                                if (vm.movePage(p, p - 1)) Haptics.tick(view)
                            }
                            RoundBtn(Icons.Default.KeyboardArrowDown, on = false, enabled = p < n - 1) {
                                if (vm.movePage(p, p + 1)) Haptics.tick(view)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (on) cs.primary else cs.surfaceContainerHighest)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, null,
            tint = if (on) cs.onPrimary else cs.onSurface.copy(alpha = if (enabled) 1f else 0.30f),
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Miniatura della pagina: icone al loro posto, widget e cartelle come riquadri. */
@Composable
private fun PagePreview(vm: LauncherViewModel, page: Int, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val conf = LocalConfiguration.current
    val ratio = conf.screenWidthDp.toFloat() / conf.screenHeightDp.toFloat().coerceAtLeast(1f)
    val cols = vm.gridCols.coerceAtLeast(1)
    val rows = vm.gridRows.coerceAtLeast(1)
    BoxWithConstraints(
        modifier
            .aspectRatio(ratio.coerceIn(0.3f, 1f))
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceContainerHighest.copy(alpha = 0.6f))
            .border(1.dp, cs.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
    ) {
        val pad = 6.dp
        val cw = (maxWidth - pad * 2) / cols
        val ch = (maxHeight - pad * 2) / rows
        val cell = minOf(cw, ch)
        vm.items.filter { it.page == page }.forEach { it0 ->
            val xo = pad + cw * it0.x
            val yo = pad + ch * it0.y
            when (it0) {
                is AppItem -> {
                    val bmp = vm.apps[it0.appId]?.icon
                    Box(Modifier.offset(xo, yo).size(cw, ch), contentAlignment = Alignment.Center) {
                        if (bmp != null) Image(bmp, null, Modifier.size(cell * 0.7f), contentScale = ContentScale.Fit)
                        else Box(Modifier.size(cell * 0.7f).clip(RoundedCornerShape(5.dp)).background(cs.onSurface.copy(alpha = 0.25f)))
                    }
                }
                else -> Box(
                    Modifier
                        .offset(xo + 2.dp, yo + 2.dp)
                        .size(cw * it0.spanX - 4.dp, ch * it0.spanY - 4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(cs.onSurface.copy(alpha = if (it0 is FolderItem) 0.28f else 0.16f))
                )
            }
        }
    }
}
