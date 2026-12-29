package com.jane.gym

import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.provider.MediaStore

// MET (Compendium 2024): pesas 3.5, trote 7.0; descanso 1.5 (supuesto).
// Gasto basal Mifflin-St Jeor: mujer, 22 años, 168 cm, 65 kg.
private const val BMR = 10 * 65 + 6.25 * 168 - 5 * 22 - 161

private fun Session.work() = sets.sumOf { it.work }
private fun Session.rest() = total - work() - cardio
private fun Session.kcal() = (BMR / 24 * (3.5 * work() + 1.5 * rest() + 7.0 * cardio) / 3_600_000).toInt()
private fun Session.density() = (100 * work() / (work() + rest()).coerceAtLeast(1)).toInt()

private fun diff(ms: Long) = (if (ms >= 0) "+" else "-") + fmt(kotlin.math.abs(ms))

fun render(c: Context, all: List<Session>, i: Int): Bitmap {
    val s = all[i]
    val rows = mutableListOf<Pair<String, Int>>()
    val light = 0xFFEBDDFF.toInt(); val accent = 0xFFB388FF.toInt()
    fun title(t: String) = rows.add(t to accent)
    fun row(t: String) = rows.add(t to light)
    title("SESIÓN ${s.n} · ${if (s.complex) "COMPLEX" else "SENCILLO"}")
    row("Total ${fmt(s.total)}   ~${s.kcal()} kcal (estimado)")
    row("Series ${fmt(s.work())}   Descanso ${fmt(s.rest())}")
    row("Cardio ${fmt(s.cardio)}   Densidad ${s.density()}%")
    row("Promedio por serie ${fmt(s.work() / s.sets.size.coerceAtLeast(1))}")
    val rests = s.sets.map { it.rest }.filter { it > 0 }
    if (rests.isNotEmpty()) row("Descanso real ${fmt(rests.average().toLong())} / meta ${fmt(s.restGoal * 1000L)}")
    if (s.complex) {
        row("Meta mínima: ${s.sets.size} de ${s.exGoal * s.setGoal} series")
        title("POR EJERCICIO")
        s.sets.groupBy { it.exercise }.forEach { (e, l) ->
            val w = l.sumOf { it.work }; val r = l.sumOf { it.rest }
            row("E$e: ${l.size} series · ${fmt(w + r)} / meta ${s.exMin}:00")
            row("     trabajo ${fmt(w)} · desc. ${fmt(r)} · prom. ${fmt(w / l.size)}")
        }
    } else {
        title("POR SERIE")
        s.sets.forEachIndexed { n, l -> row("S${n + 1}: ${fmt(l.work)} · desc. ${fmt(l.rest)}") }
    }
    if (i > 0) {
        val p = all[i - 1]
        title("VS SESIÓN ${p.n}")
        row("Total ${diff(s.total - p.total)}   Series ${diff(s.work() - p.work())}")
        row("Kcal %+d   Densidad %+d pts".format(s.kcal() - p.kcal(), s.density() - p.density()))
    }
    val shown = all.takeLast(6)
    val bmp = Bitmap.createBitmap(1080, 420 + rows.size * 64 + shown.size * 80, Bitmap.Config.RGB_565)
    val cv = Canvas(bmp); cv.drawColor(Color.BLACK)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = c.resources.getFont(R.font.anton) }
    var y = 110f
    fun text(t: String, color: Int, size: Float, x: Float = 48f) {
        paint.color = color; paint.textSize = size; cv.drawText(t, x, y, paint)
    }
    text("JaneThePro", accent, 90f); y += 90
    rows.forEach { text(it.first, it.second, 42f); y += 64 }
    y += 40; text("COMPARATIVA", accent, 48f); y += 56
    val colors = intArrayOf(0xFFB388FF.toInt(), 0xFF4A238F.toInt(), 0xFFFF4DDB.toInt())
    listOf("■ series", "■ descanso", "■ cardio").forEachIndexed { k, t -> text(t, colors[k], 34f, 48f + k * 260) }
    val max = shown.maxOf { it.total }.coerceAtLeast(1).toFloat()
    shown.forEach { q ->
        y += 80; text("S${q.n}", light, 36f)
        var x = 160f
        listOf(q.work(), q.rest(), q.cardio).forEachIndexed { k, v ->
            val w = 860 * v / max
            paint.color = colors[k]; cv.drawRect(x, y - 36, x + w, y + 6, paint); x += w
        }
    }
    return bmp
}

fun save(c: Context, b: Bitmap): Boolean = runCatching {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "gym_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/JaneThePro")
    }
    val uri = c.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
    c.contentResolver.openOutputStream(uri)!!.use { check(b.compress(Bitmap.CompressFormat.PNG, 100, it)) }
}.isSuccess
