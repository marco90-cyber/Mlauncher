package com.marco.mlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.ColorUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// =====================================================================
//  Sfondi a motivo: Silhouette, Doodle, Icone, Seamless, All-over e tinta unita.
//  Tutto disegnato in codice, offline, alla risoluzione del telefono.
// =====================================================================

/** Stili che usano le forme (la tinta unita no, ma passa dallo stesso disegno). */
val PATTERN_STYLES = setOf("silhouette", "doodle", "iconpat", "seamless", "allover")

/** Una forma inclusa: disegnata in un quadrato da -1 a 1. */
class ShapeDef(val key: String, val cat: String, val label: String, val build: () -> Path)

val SHAPE_CATS = listOf("Natura", "Spazio", "Cibo e animali", "Oggetti e simboli")

private fun rot(p: Path, deg: Float): Path {
    val m = Matrix()
    m.setRotate(deg)
    val q = Path(p)
    q.transform(m)
    return q
}

private fun starPath(n: Int, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until n * 2) {
        val a = -PI / 2 + i * PI / n
        val rr = if (i % 2 == 0) outer else inner
        val x = (cos(a) * rr).toFloat()
        val y = (sin(a) * rr).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun cw(f: Path.() -> Unit): Path = Path().apply(f)

private val BASE_SHAPES: List<ShapeDef> = listOf(
    // ---- Natura
    ShapeDef("leaf", "Natura", "Foglia") {
        cw {
            moveTo(0f, 1f)
            cubicTo(-1.1f, 0.4f, -0.9f, -0.7f, 0f, -1f)
            cubicTo(0.9f, -0.7f, 1.1f, 0.4f, 0f, 1f)
            close()
            moveTo(0f, 1f); lineTo(0f, -0.55f)
        }
    },
    ShapeDef("flower", "Natura", "Fiore") {
        cw {
            val petal = Path().apply { addOval(RectF(-0.28f, -1f, 0.28f, -0.1f), Path.Direction.CW) }
            for (i in 0 until 5) addPath(rot(petal, i * 72f))
            addCircle(0f, 0f, 0.3f, Path.Direction.CW)
        }
    },
    ShapeDef("tree", "Natura", "Albero") {
        cw {
            moveTo(0f, -1f); lineTo(0.7f, -0.1f); lineTo(-0.7f, -0.1f); close()
            moveTo(0f, -0.55f); lineTo(0.9f, 0.5f); lineTo(-0.9f, 0.5f); close()
            addRect(-0.13f, 0.5f, 0.13f, 1f, Path.Direction.CW)
        }
    },
    ShapeDef("cloud", "Natura", "Nuvola") {
        cw {
            addCircle(-0.5f, 0.15f, 0.4f, Path.Direction.CW)
            addCircle(0f, -0.2f, 0.55f, Path.Direction.CW)
            addCircle(0.52f, 0.15f, 0.42f, Path.Direction.CW)
            addRect(-0.5f, 0.15f, 0.52f, 0.57f, Path.Direction.CW)
        }
    },
    ShapeDef("sun", "Natura", "Sole") {
        cw {
            addCircle(0f, 0f, 0.5f, Path.Direction.CW)
            val ray = Path().apply { addRect(0.68f, -0.08f, 1f, 0.08f, Path.Direction.CW) }
            for (i in 0 until 8) addPath(rot(ray, i * 45f))
        }
    },
    ShapeDef("drop", "Natura", "Goccia") {
        cw {
            moveTo(0f, -1f)
            cubicTo(0.2f, -0.6f, 0.8f, -0.1f, 0.8f, 0.3f)
            cubicTo(0.8f, 0.75f, 0.45f, 1f, 0f, 1f)
            cubicTo(-0.45f, 1f, -0.8f, 0.75f, -0.8f, 0.3f)
            cubicTo(-0.8f, -0.1f, -0.2f, -0.6f, 0f, -1f)
            close()
        }
    },
    // ---- Spazio
    ShapeDef("star", "Spazio", "Stella") { starPath(5, 1f, 0.42f) },
    ShapeDef("sparkle", "Spazio", "Scintilla") {
        cw {
            moveTo(0f, -1f)
            quadTo(0.1f, -0.1f, 1f, 0f)
            quadTo(0.1f, 0.1f, 0f, 1f)
            quadTo(-0.1f, 0.1f, -1f, 0f)
            quadTo(-0.1f, -0.1f, 0f, -1f)
            close()
        }
    },
    ShapeDef("planet", "Spazio", "Pianeta") {
        cw {
            addCircle(0f, 0f, 0.6f, Path.Direction.CW)
            addPath(rot(Path().apply { addOval(RectF(-1f, -0.2f, 1f, 0.2f), Path.Direction.CW) }, -25f))
        }
    },
    ShapeDef("rocket", "Spazio", "Razzo") {
        cw {
            moveTo(0f, -1f)
            cubicTo(0.55f, -0.6f, 0.5f, 0.2f, 0.4f, 0.55f)
            lineTo(-0.4f, 0.55f)
            cubicTo(-0.5f, 0.2f, -0.55f, -0.6f, 0f, -1f)
            close()
            moveTo(0.4f, 0.1f); lineTo(0.85f, 0.75f); lineTo(0.4f, 0.55f); close()
            moveTo(-0.4f, 0.1f); lineTo(-0.4f, 0.55f); lineTo(-0.85f, 0.75f); close()
            moveTo(-0.2f, 0.62f); lineTo(0.2f, 0.62f); lineTo(0f, 1f); close()
        }
    },
    ShapeDef("moon", "Spazio", "Luna") {
        val a = Path().apply { addCircle(0f, 0f, 1f, Path.Direction.CW) }
        val b = Path().apply { addCircle(0.5f, -0.15f, 0.85f, Path.Direction.CW) }
        a.op(b, Path.Op.DIFFERENCE)
        a
    },
    ShapeDef("comet", "Spazio", "Cometa") {
        cw {
            addCircle(0.5f, -0.5f, 0.38f, Path.Direction.CW)
            moveTo(0.75f, -0.2f); lineTo(-1f, 1f); lineTo(0.2f, -0.75f); close()
        }
    },
    // ---- Cibo e animali
    ShapeDef("apple", "Cibo e animali", "Mela") {
        cw {
            addCircle(-0.38f, 0.2f, 0.62f, Path.Direction.CW)
            addCircle(0.38f, 0.2f, 0.62f, Path.Direction.CW)
            addCircle(0f, 0.3f, 0.7f, Path.Direction.CW)
            addRect(-0.05f, -0.8f, 0.05f, -0.3f, Path.Direction.CW)
            addOval(RectF(0.05f, -0.95f, 0.55f, -0.6f), Path.Direction.CW)
        }
    },
    ShapeDef("fish", "Cibo e animali", "Pesce") {
        cw {
            addOval(RectF(-0.9f, -0.45f, 0.55f, 0.45f), Path.Direction.CW)
            moveTo(0.4f, 0f); lineTo(1f, -0.5f); lineTo(1f, 0.5f); close()
        }
    },
    ShapeDef("cat", "Cibo e animali", "Gatto") {
        cw {
            addCircle(0f, 0.2f, 0.75f, Path.Direction.CW)
            moveTo(-0.7f, -0.2f); lineTo(-0.65f, -0.95f); lineTo(-0.1f, -0.5f); close()
            moveTo(0.7f, -0.2f); lineTo(0.1f, -0.5f); lineTo(0.65f, -0.95f); close()
        }
    },
    ShapeDef("mushroom", "Cibo e animali", "Fungo") {
        cw {
            moveTo(-1f, 0.1f)
            cubicTo(-1f, -0.95f, 1f, -0.95f, 1f, 0.1f)
            close()
            addRect(-0.3f, 0.1f, 0.3f, 1f, Path.Direction.CW)
        }
    },
    ShapeDef("carrot", "Cibo e animali", "Carota") {
        cw {
            moveTo(-0.35f, -0.3f); lineTo(0.35f, -0.3f); lineTo(0f, 1f); close()
            addOval(RectF(-0.4f, -1f, -0.1f, -0.3f), Path.Direction.CW)
            addOval(RectF(-0.12f, -1f, 0.12f, -0.3f), Path.Direction.CW)
            addOval(RectF(0.1f, -1f, 0.4f, -0.3f), Path.Direction.CW)
        }
    },
    ShapeDef("icecream", "Cibo e animali", "Gelato") {
        cw {
            moveTo(-0.5f, 0f); lineTo(0.5f, 0f); lineTo(0f, 1f); close()
            addCircle(0f, -0.3f, 0.6f, Path.Direction.CW)
            addCircle(0f, -0.95f, 0.14f, Path.Direction.CW)
        }
    },
    // ---- Oggetti e simboli
    ShapeDef("heart", "Oggetti e simboli", "Cuore") {
        cw {
            moveTo(0f, 0.95f)
            cubicTo(-1.3f, 0.1f, -0.9f, -0.9f, 0f, -0.35f)
            cubicTo(0.9f, -0.9f, 1.3f, 0.1f, 0f, 0.95f)
            close()
        }
    },
    ShapeDef("note", "Oggetti e simboli", "Nota") {
        cw {
            addOval(RectF(-0.8f, 0.3f, -0.1f, 0.9f), Path.Direction.CW)
            addRect(-0.2f, -0.9f, -0.05f, 0.6f, Path.Direction.CW)
            moveTo(-0.05f, -0.9f)
            cubicTo(0.3f, -0.6f, 0.9f, -0.5f, 0.8f, 0.1f)
            cubicTo(0.7f, -0.3f, 0.3f, -0.35f, -0.05f, -0.4f)
            close()
        }
    },
    ShapeDef("bolt", "Oggetti e simboli", "Fulmine") {
        cw {
            moveTo(0.2f, -1f); lineTo(0.65f, -0.15f); lineTo(0.05f, -0.15f); lineTo(-0.25f, 1f)
            lineTo(-0.05f, 0.1f); lineTo(-0.6f, 0.1f); close()
        }
    },
    ShapeDef("gem", "Oggetti e simboli", "Gemma") {
        cw {
            moveTo(-0.6f, -0.7f); lineTo(0.6f, -0.7f); lineTo(1f, -0.15f); lineTo(0f, 1f); lineTo(-1f, -0.15f); close()
        }
    },
    ShapeDef("crown", "Oggetti e simboli", "Corona") {
        cw {
            moveTo(-1f, -0.6f); lineTo(-0.5f, 0f); lineTo(0f, -0.9f); lineTo(0.5f, 0f); lineTo(1f, -0.6f)
            lineTo(1f, 0.7f); lineTo(-1f, 0.7f); close()
        }
    },
    ShapeDef("cross", "Oggetti e simboli", "Croce") {
        cw {
            addRect(-0.25f, -0.9f, 0.25f, 0.9f, Path.Direction.CW)
            addRect(-0.9f, -0.25f, 0.9f, 0.25f, Path.Direction.CW)
        }
    }
)

/** Forme in più, lette da assets/wallshapes.json (Phosphor Icons e Game-icons.net): si caricano all'avvio. */
@Volatile
private var extraShapes: List<ShapeDef> = emptyList()

/** Tutte le forme incluse: quelle disegnate a mano più quelle delle raccolte. */
val WALL_SHAPES: List<ShapeDef> get() = BASE_SHAPES + extraShapes

/** Tracciato SVG portato nel quadrato da -1 a 1, centrato. */
private fun extraPath(d: String): Path {
    return try {
        val p = androidx.core.graphics.PathParser.createPathFromPathData(d) ?: return Path()
        val b = RectF()
        p.computeBounds(b, true)
        val k = 1.9f / max(max(b.width(), b.height()), 0.001f)
        val m = Matrix()
        m.postTranslate(-b.centerX(), -b.centerY())
        m.postScale(k, k)
        p.transform(m)
        p
    } catch (e: Throwable) {
        Path()
    }
}

private fun loadExtraShapes(ctx: Context): List<ShapeDef> = try {
    val arr = JSONArray(ctx.assets.open("wallshapes.json").bufferedReader().use { it.readText() })
    (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        val d = o.getString("d")
        ShapeDef(o.getString("k"), o.getString("c"), o.getString("k").substringAfter(':')) { extraPath(d) }
    }
} catch (e: Throwable) {
    AppLog.e("Forme extra non caricate", e)
    emptyList()
}

/** I crediti da mostrare nell'app (licenza CC BY 3.0 di Game-icons.net e MIT di Phosphor). */
const val WALL_SHAPES_CREDITS =
    "Alcune forme: Game-icons.net (Lorc, Delapouite, Caro Asercion, Skoll), licenza CC BY 3.0; Phosphor Icons, licenza MIT."

private val shapePaths = HashMap<String, Path>()

private fun shapePath(key: String): Path? = synchronized(shapePaths) {
    shapePaths[key] ?: WALL_SHAPES.firstOrNull { it.key == key }?.build?.invoke()?.also { shapePaths[key] = it }
}

// =====================================================================
//  Forme personalizzate: immagini dalla galleria, emoji e testo
// =====================================================================

data class CustomShape(val id: String, val kind: String, val value: String, val tint: Boolean)

object WallShapes {
    private var dir: File? = null
    private val cache = HashMap<String, Bitmap?>()

    /** Cambia quando si aggiunge, toglie o modifica una forma: l'anteprima si ridisegna. */
    var version by mutableStateOf(0)

    fun init(ctx: Context) {
        if (dir == null) {
            dir = File(ctx.filesDir, "wallshapes").also { it.mkdirs() }
            extraShapes = loadExtraShapes(ctx)
        }
    }

    private fun indexFile() = dir?.let { File(it, "index.json") }

    @Synchronized
    fun list(): List<CustomShape> = try {
        val f = indexFile()
        if (f == null || !f.exists()) emptyList()
        else {
            val a = JSONArray(f.readText())
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                CustomShape(o.getString("id"), o.getString("k"), o.optString("v"), o.optBoolean("t", true))
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    @Synchronized
    private fun save(l: List<CustomShape>) {
        val f = indexFile() ?: return
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("k", it.kind).put("v", it.value).put("t", it.tint)) }
        f.writeText(a.toString())
    }

    fun isEmoji(s: String): Boolean = s.codePoints().anyMatch { it > 0x2100 }

    /** Testo o emoji: una nuova forma. */
    fun addText(text: String): String? {
        val t = text.trim().take(12)
        if (t.isEmpty() || dir == null) return null
        val id = java.util.UUID.randomUUID().toString()
        save(list() + CustomShape(id, "txt", t, true))
        version++
        return id
    }

    /** Immagine dalla galleria: la riduco e la salvo come PNG. */
    fun addImage(ctx: Context, uri: Uri): String? {
        val d = dir ?: return null
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (max(opts.outWidth, opts.outHeight) / sample > 768) sample *= 2
            val bm = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val k = 384f / max(bm.width, bm.height)
            val small = if (k < 1f) Bitmap.createScaledBitmap(bm, max(1, (bm.width * k).toInt()), max(1, (bm.height * k).toInt()), true) else bm
            val id = java.util.UUID.randomUUID().toString()
            File(d, "$id.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
            save(list() + CustomShape(id, "img", "", true))
            version++
            id
        } catch (e: Throwable) {
            AppLog.e("Forma dalla galleria non aggiunta", e)
            null
        }
    }

    fun setTint(id: String, tint: Boolean) {
        save(list().map { if (it.id == id) it.copy(tint = tint) else it })
        version++
    }

    fun remove(id: String) {
        save(list().filter { it.id != id })
        dir?.let { File(it, "$id.png").delete() }
        synchronized(cache) { cache.keys.filter { it.startsWith(id) }.forEach { cache.remove(it) } }
        version++
    }

    private fun hasAlpha(b: Bitmap): Boolean {
        val step = max(1, b.width / 40)
        var y = 0
        while (y < b.height) {
            var x = 0
            while (x < b.width) {
                if (android.graphics.Color.alpha(b.getPixel(x, y)) < 240) return true
                x += step
            }
            y += step
        }
        return false
    }

    /** Un'immagine senza trasparenza: tolgo lo sfondo (il colore degli angoli), così diventa una sagoma. */
    private fun cutBackground(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val corners = listOf(src.getPixel(0, 0), src.getPixel(w - 1, 0), src.getPixel(0, h - 1), src.getPixel(w - 1, h - 1))
        val br = corners.sumOf { android.graphics.Color.red(it) } / 4
        val bg = corners.sumOf { android.graphics.Color.green(it) } / 4
        val bb = corners.sumOf { android.graphics.Color.blue(it) } / 4
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val c = px[i]
            val d = hypot(
                hypot((android.graphics.Color.red(c) - br).toFloat(), (android.graphics.Color.green(c) - bg).toFloat()),
                (android.graphics.Color.blue(c) - bb).toFloat()
            )
            val a = ((d - 40f) / 60f).coerceIn(0f, 1f)
            px[i] = android.graphics.Color.argb((a * 255).toInt(), android.graphics.Color.red(c), android.graphics.Color.green(c), android.graphics.Color.blue(c))
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun textBitmap(text: String): Bitmap {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 200f; textAlign = Paint.Align.CENTER }
        val wText = max(1f, p.measureText(text))
        if (wText > 480f) p.textSize = 200f * 480f / wText
        val w = (min(max(wText, 120f), 480f) + 40f).toInt()
        val bm = Bitmap.createBitmap(w, 256, Bitmap.Config.ARGB_8888)
        val fm = p.fontMetrics
        Canvas(bm).drawText(text, w / 2f, 128f - (fm.ascent + fm.descent) / 2f, p)
        return bm
    }

    /** La bitmap della forma: [tinted] = come sagoma (si usa solo la trasparenza). */
    @Synchronized
    fun bitmap(s: CustomShape, tinted: Boolean): Bitmap? {
        val key = s.id + (if (tinted) ":t" else ":o")
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        val out: Bitmap? = try {
            if (s.kind == "txt") textBitmap(s.value)
            else {
                val f = dir?.let { File(it, "${s.id}.png") }
                val b = if (f != null && f.exists()) BitmapFactory.decodeFile(f.path) else null
                if (b == null) null else if (tinted && !hasAlpha(b)) cutBackground(b) else b
            }
        } catch (e: Throwable) {
            null
        }
        synchronized(cache) { cache[key] = out }
        return out
    }

    /** Il preset di uno sfondo con dentro le sue forme personalizzate, per salvarlo o condividerlo. */
    fun exportPreset(g: GenWall): String {
        val all = list()
        val arr = JSONArray()
        g.shapes.filter { it.startsWith("c:") }.forEach { key ->
            val s = all.firstOrNull { it.id == key.removePrefix("c:") } ?: return@forEach
            val o = JSONObject().put("id", s.id).put("k", s.kind).put("v", s.value).put("t", s.tint)
            if (s.kind == "img") {
                val f = dir?.let { File(it, "${s.id}.png") }
                if (f != null && f.exists()) o.put("png", Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
            }
            arr.put(o)
        }
        return JSONObject().put("format", "mlwall").put("v", 1).put("wall", g.toJson()).put("shapes", arr).toString()
    }

    /** Legge un preset: aggiunge le forme che mancano e restituisce lo sfondo. */
    fun importPreset(json: String): GenWall? = try {
        val o = JSONObject(json)
        if (o.optString("format") != "mlwall") null
        else {
            val have = list().map { it.id }.toMutableSet()
            val add = mutableListOf<CustomShape>()
            val arr = o.optJSONArray("shapes")
            if (arr != null) for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                val id = s.getString("id")
                if (id in have) continue
                if (s.getString("k") == "img") {
                    val png = s.optString("png")
                    if (png.isEmpty()) continue
                    val d = dir ?: continue
                    File(d, "$id.png").writeBytes(Base64.decode(png, Base64.DEFAULT))
                }
                add += CustomShape(id, s.getString("k"), s.optString("v"), s.optBoolean("t", true))
                have += id
            }
            if (add.isNotEmpty()) {
                save(list() + add)
                version++
            }
            GenWall.fromJson(o.getJSONObject("wall"))
        }
    } catch (e: Throwable) {
        AppLog.e("Preset sfondo non letto", e)
        null
    }
}

// =====================================================================
//  Disegno dei motivi
// =====================================================================

private class Item(val x: Float, val y: Float, val r: Float, val rot: Float, val idx: Int)

/** Posti per le forme, senza sovrapposizioni (con [wrap] il motivo si chiude sui bordi: serve al seamless). */
private fun scatter(
    rnd: Random, w: Float, h: Float, n: Int, rMin: Float, rMax: Float, gap: Float,
    wrap: Boolean, shapes: Int, pre: List<Item> = emptyList()
): List<Item> {
    val out = ArrayList<Item>()
    val all = ArrayList<Item>(pre)
    var attempts = 0
    val maxAttempts = n * 18
    while (out.size < n && attempts < maxAttempts) {
        attempts++
        val r = rMin + rnd.nextFloat() * (rMax - rMin)
        val x = if (wrap) rnd.nextFloat() * w else -r * 0.3f + rnd.nextFloat() * (w + r * 0.6f)
        val y = if (wrap) rnd.nextFloat() * h else -r * 0.3f + rnd.nextFloat() * (h + r * 0.6f)
        var ok = true
        for (q in all) {
            var dx = abs(x - q.x)
            var dy = abs(y - q.y)
            if (wrap) {
                dx = min(dx, w - dx)
                dy = min(dy, h - dy)
            }
            if (hypot(dx, dy) < (r + q.r) * gap) {
                ok = false
                break
            }
        }
        if (ok) {
            val item = Item(x, y, r, rnd.nextFloat() * 360f, rnd.nextInt(max(1, shapes)))
            out += item
            all += item
        }
    }
    return out
}

private fun hsl(c: Int, l: Float, sMul: Float = 1f): Int {
    val v = FloatArray(3)
    ColorUtils.colorToHSL(c, v)
    v[1] = (v[1] * sMul).coerceIn(0f, 1f)
    v[2] = l.coerceIn(0f, 1f)
    return ColorUtils.HSLToColor(v)
}

private fun lightnessOf(c: Int): Float {
    val v = FloatArray(3)
    ColorUtils.colorToHSL(c, v)
    return v[2]
}

/** Colori degli oggetti: tono su tono, colori scelti o a contrasto. */
private fun objectColors(g: GenWall, bg: Int): List<Int> {
    val gradEnds = if (g.bgGrad) 2 else 1
    val palette = g.colors.drop(gradEnds)
    val l = lightnessOf(bg)
    val tone = listOf(hsl(bg, if (l > 0.5f) l - 0.1f else l + 0.1f))
    val contrast = listOf(hsl(bg, if (l > 0.5f) 0.16f else 0.92f, 0.9f))
    return when (g.objMode) {
        "tone" -> tone
        "contrast" -> contrast
        "palette" -> palette.ifEmpty { contrast }
        else -> if (g.style == "silhouette") tone else palette.ifEmpty { contrast }
    }
}

private fun drawBackground(g: GenWall, c: Canvas, w: Int, h: Int, bg: Int) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    if (g.bgGrad && g.colors.size > 1) {
        val ang = g.angle * PI.toFloat()
        val big = max(w, h).toFloat()
        val dx = cos(ang) * big / 2f
        val dy = sin(ang) * big / 2f
        p.shader = LinearGradient(w / 2f - dx, h / 2f - dy, w / 2f + dx, h / 2f + dy, bg, g.colors[1], Shader.TileMode.CLAMP)
    } else p.color = bg
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
}

private class ShapeSet(val keys: List<String>, val customs: Map<String, CustomShape>)

private fun activeShapes(g: GenWall): ShapeSet {
    val customs = WallShapes.list().associateBy { "c:" + it.id }
    val keys = if (g.shapes.isEmpty()) WALL_SHAPES.map { it.key }
    else g.shapes.filter { k -> if (k.startsWith("c:")) customs.containsKey(k) else WALL_SHAPES.any { it.key == k } }
    return ShapeSet(keys.ifEmpty { WALL_SHAPES.map { it.key } }, customs)
}

/** Disegna una forma (inclusa o personalizzata) centrata in [x],[y], di raggio [r]. */
private fun drawShape(
    c: Canvas, set: ShapeSet, key: String, x: Float, y: Float, r: Float, rotDeg: Float, color: Int,
    stroke: Float, forceTint: Boolean
) {
    val cs = set.customs[key]
    if (cs != null) {
        val tinted = forceTint || cs.tint || (cs.kind == "txt" && !WallShapes.isEmoji(cs.value))
        val bm = WallShapes.bitmap(cs, tinted) ?: return
        val k = 2f * r / max(bm.width, bm.height)
        val hw = bm.width * k / 2f
        val hh = bm.height * k / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (tinted) p.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        c.save()
        c.translate(x, y)
        c.rotate(rotDeg)
        c.drawBitmap(bm, null, RectF(-hw, -hh, hw, hh), p)
        c.restore()
        return
    }
    val path = shapePath(key) ?: return
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color
    if (stroke > 0f) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = stroke / r
        p.strokeJoin = Paint.Join.ROUND
        p.strokeCap = Paint.Cap.ROUND
    } else p.style = Paint.Style.FILL
    c.save()
    c.translate(x, y)
    c.rotate(rotDeg)
    c.scale(r, r)
    c.drawPath(path, p)
    c.restore()
}

/** Piccoli segni tra i disegni del doodle: puntini, più, onde. */
private fun drawDoodleMark(c: Canvas, rnd: Random, x: Float, y: Float, r: Float, color: Int, sw: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeWidth = sw
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        style = Paint.Style.STROKE
    }
    when (rnd.nextInt(4)) {
        0 -> { p.style = Paint.Style.FILL; c.drawCircle(x, y, r * 0.35f, p) }
        1 -> { c.drawLine(x - r * 0.6f, y, x + r * 0.6f, y, p); c.drawLine(x, y - r * 0.6f, x, y + r * 0.6f, p) }
        2 -> c.drawCircle(x, y, r * 0.45f, p)
        else -> {
            val path = Path()
            val a = rnd.nextFloat() * 360f
            c.save(); c.translate(x, y); c.rotate(a)
            path.moveTo(-r, 0f)
            path.cubicTo(-r * 0.6f, -r * 0.7f, -r * 0.2f, -r * 0.7f, 0f, 0f)
            path.cubicTo(r * 0.2f, r * 0.7f, r * 0.6f, r * 0.7f, r, 0f)
            c.drawPath(path, p)
            c.restore()
        }
    }
}

/** Sfondo a tinta unita (o sfumato) e motivi: il punto d'ingresso da genWall. */
fun drawPatternStyle(g: GenWall, c: Canvas, w: Int, h: Int) {
    val bg = g.colors.firstOrNull() ?: 0xFF3A7BFF.toInt()
    drawBackground(g, c, w, h, bg)
    if (g.style !in PATTERN_STYLES) return
    val set = activeShapes(g)
    val nShapes = set.keys.size
    val cols = objectColors(g, bg)
    val rnd = Random(g.seed.toLong() * 7919L + g.style.hashCode())
    val minDim = min(w, h).toFloat()
    val dens = g.density.coerceIn(0f, 1f)
    val size = g.size.coerceIn(0f, 1f)
    fun col(i: Int) = cols[((i % cols.size) + cols.size) % cols.size]
    fun coverage(base: Float, k: Float) = base + dens * k
    fun count(cov: Float, r: Float, wd: Float, ht: Float) = (cov * wd * ht / (PI.toFloat() * r * r)).toInt().coerceIn(1, 700)

    when (g.style) {
        "silhouette" -> {
            val r0 = minDim * (0.04f + size * 0.12f)
            val items = scatter(rnd, w.toFloat(), h.toFloat(), count(coverage(0.12f, 0.5f), r0, w.toFloat(), h.toFloat()), r0 * 0.7f, r0 * 1.3f, 0.95f, false, nShapes)
            items.forEachIndexed { i, it ->
                drawShape(c, set, set.keys[it.idx], it.x, it.y, it.r, it.rot, col(i), 0f, true)
            }
        }
        "doodle" -> {
            val r0 = minDim * (0.03f + size * 0.07f)
            val sw = max(1.4f, r0 * 0.16f)
            val items = scatter(rnd, w.toFloat(), h.toFloat(), count(coverage(0.1f, 0.4f), r0, w.toFloat(), h.toFloat()), r0 * 0.75f, r0 * 1.25f, 1.0f, false, nShapes)
            items.forEachIndexed { i, it ->
                drawShape(c, set, set.keys[it.idx], it.x, it.y, it.r, it.rot, col(i), sw, true)
            }
            val marks = scatter(rnd, w.toFloat(), h.toFloat(), items.size, r0 * 0.25f, r0 * 0.4f, 1.15f, false, 1, items)
            marks.forEachIndexed { i, it -> drawDoodleMark(c, rnd, it.x, it.y, it.r, col(i + 1), sw) }
        }
        "iconpat" -> {
            val r0 = minDim * (0.03f + size * 0.07f)
            val cell = r0 * (3.6f - dens * 1.6f)
            val nx = ceil(w / cell).toInt() + 2
            val ny = ceil(h / (cell * 0.9f)).toInt() + 2
            for (j in 0 until ny) for (i in 0 until nx) {
                val x = (i - 0.5f + if (j % 2 == 1) 0.5f else 0f) * cell
                val y = (j - 0.5f) * cell * 0.9f
                drawShape(c, set, set.keys[(i + j * 2) % nShapes], x, y, r0, 0f, col(i + j), 0f, true)
            }
        }
        "seamless" -> {
            val t = (minDim * (0.3f + (1f - dens) * 0.5f)).toInt().coerceAtLeast(24)
            val tile = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888)
            val tc = Canvas(tile)
            val r0 = t * (0.1f + size * 0.14f)
            val items = scatter(rnd, t.toFloat(), t.toFloat(), count(0.35f, r0, t.toFloat(), t.toFloat()), r0 * 0.75f, r0 * 1.2f, 0.95f, true, nShapes)
            items.forEachIndexed { i, it ->
                for (ox in -1..1) for (oy in -1..1) {
                    val x = it.x + ox * t
                    val y = it.y + oy * t
                    if (x + it.r < 0 || x - it.r > t || y + it.r < 0 || y - it.r > t) continue
                    drawShape(tc, set, set.keys[it.idx], x, y, it.r, it.rot, col(i), 0f, false)
                }
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        }
        else -> {
            // all-over: grandi illustrazioni su tutta la superficie, con le piccole a riempire i vuoti
            val r0 = minDim * (0.08f + size * 0.12f)
            val big = scatter(rnd, w.toFloat(), h.toFloat(), count(coverage(0.25f, 0.3f), r0 * 1.5f, w.toFloat(), h.toFloat()), r0 * 1.1f, r0 * 1.9f, 0.85f, false, nShapes)
            val small = scatter(rnd, w.toFloat(), h.toFloat(), big.size * 3, r0 * 0.35f, r0 * 0.7f, 0.9f, false, nShapes, big)
            (big + small).forEachIndexed { i, it ->
                drawShape(c, set, set.keys[it.idx], it.x, it.y, it.r, it.rot, col(i), 0f, false)
            }
        }
    }
}

/** Piccola anteprima di una forma, per sceglierla nell'editor. */
fun shapeThumb(key: String, size: Int, color: Int): Bitmap {
    val bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val set = ShapeSet(listOf(key), WallShapes.list().associateBy { "c:" + it.id })
    drawShape(Canvas(bm), set, key, size / 2f, size / 2f, size * 0.42f, 0f, color, 0f, true)
    return bm
}

/** I bytes PNG di una bitmap (per l'esportazione in galleria). */
fun pngBytes(b: Bitmap): ByteArray {
    val o = ByteArrayOutputStream()
    b.compress(Bitmap.CompressFormat.PNG, 100, o)
    return o.toByteArray()
}
