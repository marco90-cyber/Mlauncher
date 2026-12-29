package com.marco.mlauncher

import android.content.SharedPreferences
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Impostazioni: valori sbagliati dai file e valori per orientamento nei backup. */
class SettingsTest {
    private class FakePrefs : SharedPreferences {
        val map = HashMap<String, Any?>()
        @Suppress("UNCHECKED_CAST")
        private fun <T> read(k: String?, def: T): T = if (map.containsKey(k)) map[k] as T else def
        override fun getAll(): MutableMap<String, *> = HashMap(map)
        override fun getString(k: String?, d: String?): String? = read(k, d)
        override fun getStringSet(k: String?, d: MutableSet<String>?): MutableSet<String>? = read(k, d)
        override fun getInt(k: String?, d: Int): Int = read(k, d)
        override fun getLong(k: String?, d: Long): Long = read(k, d)
        override fun getFloat(k: String?, d: Float): Float = read(k, d)
        override fun getBoolean(k: String?, d: Boolean): Boolean = read(k, d)
        override fun contains(k: String?): Boolean = map.containsKey(k)
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private fun put(k: String?, v: Any?): SharedPreferences.Editor { map[k!!] = v; return this }
            override fun putString(k: String?, v: String?) = put(k, v)
            override fun putStringSet(k: String?, v: MutableSet<String>?) = put(k, v)
            override fun putInt(k: String?, v: Int) = put(k, v)
            override fun putLong(k: String?, v: Long) = put(k, v)
            override fun putFloat(k: String?, v: Float) = put(k, v)
            override fun putBoolean(k: String?, v: Boolean) = put(k, v)
            override fun remove(k: String?): SharedPreferences.Editor { map.remove(k); return this }
            override fun clear(): SharedPreferences.Editor { map.clear(); return this }
            override fun commit() = true
            override fun apply() = Unit
        }
    }

    @Test fun wrongType_isIgnoredAndNotSaved() {
        val sp = FakePrefs()
        val s = LauncherSettings(sp)
        val before = s.matOpacity
        s.set("matOpacity", "tanto")
        assertEquals(before, s.matOpacity)
        assertFalse("un valore illeggibile non va salvato", sp.contains("matOpacity"))
    }

    @Test fun backup_keepsBothOrientations_whateverThePhoneIs() {
        val from = LauncherSettings(FakePrefs())
        from.set("cols", 5)
        from.actualLand = true
        from.set("cols", 9)
        val dump = JSONObject(from.dump().toString())
        for (land in listOf(false, true)) {
            val to = LauncherSettings(FakePrefs())
            to.actualLand = land
            to.load(dump)
            assertEquals(5, to.colsOf(false))
            assertEquals(9, to.colsOf(true))
        }
    }

    @Test fun oldMaterial_becomesTheClosestOne() {
        val s = LauncherSettings(FakePrefs())
        s.set("matStyle", "solid")
        assertEquals("fluent", s.matStyle)
    }
}
