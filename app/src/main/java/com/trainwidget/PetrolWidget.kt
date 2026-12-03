package com.trainwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.widget.RemoteViews
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

data class Fill(val ts: Long, val amt: Double)

object Petrol {
    private fun p(c: Context) = c.getSharedPreferences("petrol", Context.MODE_PRIVATE)

    fun all(c: Context): List<Fill> = (p(c).getString("fills", "") ?: "").split(";").filter { it.isNotBlank() }.mapNotNull {
        val a = it.split(","); val t = a.getOrNull(0)?.toLongOrNull(); val v = a.getOrNull(1)?.toDoubleOrNull()
        if (t != null && v != null) Fill(t, v) else null
    }
    private fun save(c: Context, l: List<Fill>) = p(c).edit().putString("fills", l.joinToString(";") { "${it.ts},${it.amt}" }).apply()
    fun add(c: Context, amt: Double) = save(c, all(c) + Fill(System.currentTimeMillis(), amt))
    fun undo(c: Context) = save(c, all(c).dropLast(1))

    fun updateAll(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        m.getAppWidgetIds(ComponentName(c, PetrolWidget::class.java)).forEach { PetrolWidget.update(c, m, it) }
    }
}

class PetrolWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = ids.forEach { update(ctx, mgr, it) }
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, o: Bundle) = update(ctx, mgr, id)

    companion object {
        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val o = mgr.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).coerceAtLeast(100)
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160).coerceAtLeast(100)
            val bmp = draw(w, h, Petrol.all(ctx), ctx.resources.displayMetrics.density)
            val rv = RemoteViews(ctx.packageName, R.layout.petrol_widget)
            rv.setImageViewBitmap(R.id.img, bmp)
            val pi = PendingIntent.getActivity(
                ctx, 1, Intent(ctx, AddActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.add, pi)
            mgr.updateAppWidget(id, rv)
        }

        private val inr: NumberFormat = NumberFormat.getInstance(Locale("en", "IN")).apply { maximumFractionDigits = 2 }
        fun money(v: Double) = "₹" + inr.format(v)

        private fun draw(wDp: Int, hDp: Int, fills: List<Fill>, density: Float): Bitmap {
            val sc = minOf(density, 760f / maxOf(wDp, hDp))
            val bmp = Bitmap.createBitmap((wDp * sc).toInt(), (hDp * sc).toInt(), Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp); c.scale(sc, sc)
            val W = wDp.toFloat(); val H = hDp.toFloat()
            val f = (minOf(W, H) / 150f).coerceIn(0.85f, 1.5f)
            val pad = 9f
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Render.BG }
            c.drawRoundRect(0f, 0f, W, H, 18f, 18f, fillP)
            val bord = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF222222.toInt(); style = Paint.Style.STROKE; strokeWidth = 1f }
            c.drawRoundRect(0.5f, 0.5f, W - 0.5f, H - 0.5f, 18f, 18f, bord)

            // header: "petrol  3 fills" / big total
            val total = fills.sumOf { it.amt }
            val pT = Render.tp(11f * f, Render.G, Render.MONO_B)
            val y0 = pad + 11f * f
            c.drawText("petrol", pad, y0, pT)
            val pS = Render.tp(7.5f * f, Render.DIM)
            c.drawText("  ${fills.size} fill" + if (fills.size == 1) "" else "s", pad + pT.measureText("petrol"), y0, pS)
            val pTot = Render.tp(15f * f, Render.HI, Render.MONO_B)
            val y1 = y0 + 4f + 15f * f
            c.drawText(Render.ellipsize("total " + money(total), pTot, W - pad * 2), pad, y1, pTot)
            val ruleY = y1 + 6f
            val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Render.DIM; style = Paint.Style.STROKE; strokeWidth = 0.8f; pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f) }
            c.drawLine(pad, ruleY, W - pad, ruleY, rule)

            // footer: [+] add fill
            val btn = 22f; val btnTop = H - pad - btn
            val b = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f; color = Render.BORDER }
            c.drawRect(pad + 0.5f, btnTop + 0.5f, pad + btn - 0.5f, btnTop + btn - 0.5f, b)
            val pl = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = Render.G; strokeCap = Paint.Cap.ROUND }
            val cx = pad + btn / 2; val cy = btnTop + btn / 2
            c.drawLine(cx - 5f, cy, cx + 5f, cy, pl); c.drawLine(cx, cy - 5f, cx, cy + 5f, pl)
            c.drawText("add fill", pad + btn + 6f, cy + 2.5f * f, Render.tp(7.5f * f, Render.DIM))

            // list: oldest -> newest, newest row inverted
            val top = ruleY + 5f; val bottom = btnTop - 4f
            val pRow = Render.tp(8.8f * f, Render.FG)
            val rowH = (pRow.fontMetrics.descent - pRow.fontMetrics.ascent) + 3f
            val maxRows = ((bottom - top) / rowH).toInt()
            if (fills.isEmpty()) {
                c.drawText("no fills yet", pad, top + rowH, Render.tp(8.5f * f, Render.DIM))
                return bmp
            }
            val moreRow = fills.size > maxRows && maxRows > 1
            val shown = fills.takeLast(if (moreRow) maxRows - 1 else maxRows.coerceAtLeast(1))
            var y = top
            if (moreRow) {
                c.drawText("+${fills.size - shown.size} earlier", pad, y - pRow.fontMetrics.ascent, Render.tp(8f * f, Render.DIM))
                y += rowH
            }
            val thisYear = Calendar.getInstance().get(Calendar.YEAR)
            shown.forEachIndexed { i, fl ->
                val last = i == shown.size - 1
                val cal = Calendar.getInstance().apply { timeInMillis = fl.ts }
                val d = SimpleDateFormat(if (cal.get(Calendar.YEAR) == thisYear) "dd MMM" else "dd MMM yy", Locale.getDefault()).format(Date(fl.ts))
                val p = Render.tp(8.8f * f, if (last) 0xFF000000.toInt() else Render.FG, if (last) Render.MONO_B else Render.MONO)
                if (last) c.drawRect(pad - 3f, y - 1f, W - pad + 3f, y + rowH - 1f, Paint().apply { color = Render.FG })
                val base = y - p.fontMetrics.ascent
                c.drawText(d, pad, base, p.apply { if (!last) color = Render.DIM })
                val a = money(fl.amt)
                c.drawText(a, W - pad - p.measureText(a), base, p.apply { if (!last) color = Render.FG })
                y += rowH
            }
            return bmp
        }
    }
}
