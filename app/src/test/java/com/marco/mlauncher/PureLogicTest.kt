package com.marco.mlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Piccole funzioni senza Android: nomi della cache delle icone, sfocatura. */
class PureLogicTest {
    @Test fun iconCacheName_isStableSafeAndDistinct() {
        val a = iconCacheName("com.whatsapp", "com.whatsapp.Main")
        assertEquals(a, iconCacheName("com.whatsapp", "com.whatsapp.Main"))
        assertNotEquals(a, iconCacheName("com.whatsapp", "com.whatsapp.Other"))
        assertNotEquals(iconCacheName("com.marco.mlauncher", "action:page:1"), iconCacheName("com.marco.mlauncher", "action:page:2"))
        assertTrue("solo caratteri adatti a un nome di file: $a", Regex("[a-z0-9_]+").matches(a))
    }

    @Test fun boxBlur_leavesFlatColorUntouched() {
        val c = 0xFF336699.toInt()
        val px = IntArray(12 * 9) { c }
        boxBlur(px, 12, 9, 3)
        assertTrue(px.all { it == c })
    }

    @Test fun boxBlur_spreadsALightAndKeepsOpacity() {
        val w = 15
        val h = 15
        val px = IntArray(w * h) { 0xFF000000.toInt() }
        px[7 * w + 7] = 0xFFFFFFFF.toInt()
        boxBlur(px, w, h, 2)
        assertTrue("resta tutto opaco", px.all { (it ushr 24) == 255 })
        val center = px[7 * w + 7] and 255
        assertTrue("il punto luminoso si attenua", center in 1..254)
        assertTrue("la luce arriva ai vicini", (px[7 * w + 8] and 255) > 0 && (px[6 * w + 7] and 255) > 0)
        assertEquals("lontano resta nero", 0, px[0] and 255)
        // simmetrica
        assertEquals(px[7 * w + 5], px[7 * w + 9])
        assertEquals(px[5 * w + 7], px[9 * w + 7])
    }

    @Test fun isVirtualId_recognisesActionsAndPins() {
        assertTrue(isVirtualId("com.marco.mlauncher/action:drawer"))
        assertTrue(isVirtualId("com.marco.mlauncher/action:page:3"))
        assertTrue(isVirtualId("com.android.chrome/pin:abc"))
        assertTrue(!isVirtualId("com.marco.mlauncher/com.marco.mlauncher.SettingsActivity"))
        assertTrue(!isVirtualId("com.whatsapp/com.whatsapp.Main"))
        assertTrue("un'app che si chiama action ma non è un'Azione", !isVirtualId("action.app/com.x.Main"))
    }

    @Test fun accentedNames_sortWithTheirLetter() {
        assertEquals(listOf("Eco", "Édition", "Zoom"), listOf("Zoom", "Édition", "Eco").sortedBy { sortKey(it) })
        assertEquals('E', letterOf("È ora"))
        assertEquals('#', letterOf("7-Zip"))
        assertEquals('#', letterOf(""))
    }

    @Test fun drop_isQuickNearbyAndNeverTooSlow() {
        assertEquals(100, dropDuration(0f))
        assertEquals(500, dropDuration(5000f))
        assertTrue("più lontano, più tempo", dropDuration(150f) < dropDuration(400f))
    }

    @Test fun folderRadius_isBetweenIconAndCellEdge() {
        val r = folderRadius(cellHalf = 120f, iconSize = 160f)
        assertTrue("oltre l'icona visibile, dentro la cella: $r", r > 0.92f * 80f && r < 120f)
    }
}
