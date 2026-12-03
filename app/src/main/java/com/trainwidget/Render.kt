package com.trainwidget

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils

/** Draws the widget as one bitmap in the same terminal look as index.html (black, monospace, green accent). */
object Render {
    internal const val BG = 0xFF000000.toInt()
    internal const val FG = 0xFFD4D4D4.toInt()
    internal const val DIM = 0xFF6E6E6E.toInt()
    internal const val HI = 0xFFFFFFFF.toInt()
    internal const val G = 0xFF3FDC6E.toInt()
    internal const val ML = 0xFF262626.toInt()   // map interior
    internal const val MC = 0xFF5C5C5C.toInt()   // map state edge
    internal const val BORDER = 0xFF444444.toInt()
    internal const val WARN = 0xFFE5A84B.toInt()
    internal val MONO = Typeface.MONOSPACE
    internal val MONO_B = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

    internal fun tp(size: Float, color: Int, face: Typeface = MONO) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color; typeface = face
    }

    private fun layout(s: String, p: TextPaint, w: Float, maxLines: Int) =
        StaticLayout.Builder.obtain(s, 0, s.length, p, w.toInt().coerceAtLeast(1))
            .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

    internal fun ellipsize(s: String, p: TextPaint, w: Float) = TextUtils.ellipsize(s, p, w.coerceAtLeast(1f), TextUtils.TruncateAt.END).toString()

    private fun age(t: Long): String {
        if (t == 0L) return "not fetched"
        val s = (System.currentTimeMillis() - t) / 1000
        return if (s < 60) "${s}s ago" else if (s < 5400) "${s / 60}m ago" else "${s / 3600}h ago"
    }

    fun bitmap(wDp: Int, hDp: Int, num: String, name: String, s: Snap?, err: String, fetchedAt: Long, busy: Boolean, density: Float): Bitmap {
        val sc = minOf(density, 760f / maxOf(wDp, hDp))
        val bmp = Bitmap.createBitmap((wDp * sc).toInt(), (hDp * sc).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(sc, sc)
        val W = wDp.toFloat(); val H = hDp.toFloat()
        val f = (minOf(W, H) / 150f).coerceIn(0.85f, 1.5f)
        val pad = 9f

        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG }
        c.drawRoundRect(0f, 0f, W, H, 18f, 18f, fillP)
        val bord = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF222222.toInt(); style = Paint.Style.STROKE; strokeWidth = 1f }
        c.drawRoundRect(0.5f, 0.5f, W - 0.5f, H - 0.5f, 18f, 18f, bord)

        // ---- header: "12951  Mumbai Rajdhani" then "LIVE · delay 12 min", then dashed rule
        val pNum = tp(12f * f, G, MONO_B); val pName = tp(10.5f * f, HI, MONO_B)
        val y0 = pad + 12f * f
        val nw = pNum.measureText(num + "  ")
        c.drawText(num, pad, y0, pNum)
        c.drawText(ellipsize(name, pName, W - pad * 2 - nw), pad + nw, y0, pName)
        val y1 = y0 + 4f + 8f * f
        val pS = tp(7.5f * f, DIM)
        if (s == null) {
            c.drawText(if (err.isNotEmpty()) "error" else "no data yet", pad, y1, pS)
        } else {
            val st = if (s.live) "LIVE" else s.status.replace('-', ' ').uppercase()
            val stP = tp(7.5f * f, if (s.live) G else DIM)
            c.drawText(st, pad, y1, stP)
            val dl = s.delay?.let { " · delay $it min" } ?: ""
            c.drawText(dl, pad + stP.measureText(st), y1, pS)
        }
        val ruleY = y1 + 5f
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DIM; style = Paint.Style.STROKE; strokeWidth = 0.8f; pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f) }
        c.drawLine(pad, ruleY, W - pad, ruleY, rule)

        val top = ruleY + 6f
        val btn = 22f
        val btnTop = H - pad - btn
        val leftW = (W - pad * 2) * 0.55f

        drawRefresh(c, pad, btnTop, btn, busy)
        val footP = tp(7f * f, if (err.isNotEmpty() && !busy) WARN else DIM)
        val foot = if (busy) "…" else if (err.isNotEmpty()) "! $err" else age(fetchedAt)
        if (busy) footP.color = G
        c.drawText(ellipsize(foot, footP, leftW - btn - 6f), pad + btn + 6f, btnTop + btn / 2 + 2.5f * f, footP)

        if (s == null) {
            val msg = if (err.isNotEmpty()) err else "press [↻] to fetch\nlive status"
            val l = layout(msg, tp(8.5f * f, DIM), W - pad * 2, 6)
            c.save(); c.translate(pad, top + 2f); l.draw(c); c.restore()
            return bmp
        }

        // ---- left: 3-dot timeline
        val bottom = btnTop - 5f
        val bh = bottom - top
        val lineX = pad + 5f
        val ya = top + bh * 0.15f; val yb = top + bh * 0.5f; val yc = top + bh * 0.85f
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.6f; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        lp.color = G; c.drawLine(lineX, ya, lineX, yb, lp)
        lp.color = 0xFF3A3A3A.toInt(); lp.pathEffect = DashPathEffect(floatArrayOf(2.5f, 3.5f), 0f); c.drawLine(lineX, yb, lineX, yc, lp)
        val d = Paint(Paint.ANTI_ALIAS_FLAG)
        d.style = Paint.Style.FILL; d.color = 0xFF8A8A8A.toInt(); c.drawCircle(lineX, ya, 3f * f, d)
        d.color = BG; c.drawCircle(lineX, yc, 3f * f, d)
        d.style = Paint.Style.STROKE; d.strokeWidth = 1.4f; d.color = DIM; c.drawCircle(lineX, yc, 3f * f, d)
        d.style = Paint.Style.FILL; d.color = 0x553FDC6E; c.drawCircle(lineX, yb, 7.5f * f, d)
        d.color = if (s.curIsStation) HI else G; c.drawCircle(lineX, yb, 4.4f * f, d)

        val tx = lineX + 11f; val tw = pad + leftW - tx
        val nameP = tp(8.8f * f, FG); val curP = tp(9f * f, 0xFF000000.toInt(), MONO_B)
        val timeP = tp(7.3f * f, DIM); val curTimeP = tp(7.3f * f, 0xFF3A3A3A.toInt())
        val lh = layout("A", nameP, 100f, 1).height.toFloat(); val th = layout("0", timeP, 100f, 1).height.toFloat()
        val per = bh * 0.35f
        val mode = if (per >= 2 * lh + th + 4f) 2 else if (per >= lh + th + 4f) 1 else 0

        fun row(y: Float, st: Stop?, fallback: String, cur: Boolean) {
            val lines = if (mode == 2) 2 else 1
            val l = layout(st?.name ?: fallback, if (cur) curP else nameP, tw - (if (cur) 6f else 0f), lines)
            val showTime = st != null && (cur || mode >= 1)
            val bhgt = l.height + if (showTime) th else 0f
            val top0 = y - bhgt / 2
            if (cur) { // inverted row like the selected result in the page
                val r = Paint().apply { color = FG }
                c.drawRect(tx - 3f, top0 - 2f, pad + leftW, top0 + bhgt + 2f, r)
            }
            val x = tx + if (cur) 0f else 0f
            c.save(); c.translate(if (cur) x else x, top0); l.draw(c); c.restore()
            if (showTime) c.drawText(st!!.time, x, top0 + l.height + th * 0.8f, if (cur) curTimeP else timeP)
        }
        row(ya, s.prev, "origin", false)
        row(yb, s.cur, "", true)
        row(yc, s.next, "destination", false)

        drawMap(c, s, pad + leftW + 6f, top, W - pad, H - pad, f)
        return bmp
    }

    /** [↻] button: bordered square with a circular arrow, drawn with paths so it needs no font glyph. */
    internal fun drawRefresh(c: Canvas, l: Float, t: Float, size: Float, busy: Boolean) {
        val col = if (busy) G else FG
        val b = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f; color = if (busy) G else BORDER }
        c.drawRect(l + 0.5f, t + 0.5f, l + size - 0.5f, t + size - 0.5f, b)
        val cx = l + size / 2; val cy = t + size / 2; val r = size * 0.27f
        val a = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.7f; color = col; strokeCap = Paint.Cap.ROUND }
        c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -60f, 290f, false, a)
        // arrow head at the arc's end (angle 230° measured clockwise from 3 o'clock)
        val ang = Math.toRadians(230.0)
        val ex = cx + r * Math.cos(ang).toFloat(); val ey = cy + r * Math.sin(ang).toFloat()
        val tan = ang + Math.PI / 2
        val tx = Math.cos(tan).toFloat(); val ty = Math.sin(tan).toFloat()
        val nx = -ty; val ny = tx
        val k = size * 0.2f
        val head = Path().apply {
            moveTo(ex + tx * k, ey + ty * k)
            lineTo(ex + nx * k * 0.7f, ey + ny * k * 0.7f)
            lineTo(ex - nx * k * 0.7f, ey - ny * k * 0.7f)
            close()
        }
        a.style = Paint.Style.FILL; c.drawPath(head, a)
    }

    /** Character-grid minimap, same idea as the page: ▒ state edges, · state fill, * route, o stops, ● train. */
    private fun drawMap(c: Canvas, s: Snap, rl: Float, rt: Float, rr: Float, rb: Float, f: Float) {
        val rw = rr - rl; val rh = rb - rt
        val fp = ArrayList<IntArray>()
        s.route.forEach { p -> val k = Geo.cell(p[0], p[1]); val l = fp.lastOrNull(); if (l == null || l[0] != k[0] || l[1] != k[1]) fp.add(k) }
        if (fp.isEmpty()) return
        val g = Geo.grid; val C = Geo.C; val R = Geo.R
        val cv = Geo.covered(fp)
        var minx = C; var maxx = 0; var miny = R; var maxy = 0
        for (y in 0 until R) for (x in 0 until C) { val v = g[y * C + x].toInt()
            if (v != 0 && cv[v]) { if (x < minx) minx = x; if (x > maxx) maxx = x; if (y < miny) miny = y; if (y > maxy) maxy = y } }
        if (maxx < minx) return
        val bw = maxx - minx + 1; val bh = maxy - miny + 1

        val probe = tp(10f, FG)
        val cwR = probe.measureText("M") / 10f
        val fm0 = probe.fontMetrics; val chR = (fm0.descent - fm0.ascent) / 10f
        val fsMin = 4.4f * f
        var k = 1
        while (((bw + k - 1) / k) * cwR * fsMin > rw || ((bh + k - 1) / k) * chR * fsMin > rh) k++
        val cols = (bw + k - 1) / k; val rows = (bh + k - 1) / k
        val fs = minOf(rw / (cols * cwR), rh / (rows * chR), 11f * f)

        // majority vote of covered states per k×k block
        val idm = IntArray(cols * rows)
        for (cy in 0 until rows) for (cx in 0 until cols) {
            var best = 0
            if (k == 1) { val v = g[(miny + cy) * C + minx + cx].toInt(); best = if (v != 0 && cv[v]) v else 0 }
            else {
                val cnt = HashMap<Int, Int>(); var bn = 0
                for (dy in 0 until k) for (dx in 0 until k) {
                    val x = minx + cx * k + dx; val y = miny + cy * k + dy
                    if (x > maxx || y > maxy) continue
                    val v = g[y * C + x].toInt()
                    if (v != 0 && cv[v]) { val n = (cnt[v] ?: 0) + 1; cnt[v] = n; if (n > bn) { bn = n; best = v } }
                }
            }
            idm[cy * cols + cx] = best
        }
        fun at(x: Int, y: Int) = if (x < 0 || y < 0 || x >= cols || y >= rows) 0 else idm[y * cols + x]
        val chr = Array(rows) { arrayOfNulls<String>(cols) }
        val col = Array(rows) { IntArray(cols) }
        for (y in 0 until rows) for (x in 0 until cols) {
            val v = idm[y * cols + x]; if (v == 0) continue
            val edge = at(x - 1, y) != v || at(x + 1, y) != v || at(x, y - 1) != v || at(x, y + 1) != v
            chr[y][x] = if (edge) "▒" else "·"; col[y][x] = if (edge) MC else ML
        }
        fun toC(p: IntArray) = intArrayOf(((p[0] - minx) / k).coerceIn(0, cols - 1), ((p[1] - miny) / k).coerceIn(0, rows - 1))
        val pts = ArrayList<IntArray>()
        fp.forEach { val q = toC(it); val l = pts.lastOrNull(); if (l == null || l[0] != q[0] || l[1] != q[1]) pts.add(q) }
        fun put(x: Int, y: Int, ch: String, co: Int) { if (x in 0 until cols && y in 0 until rows) { chr[y][x] = ch; col[y][x] = co } }
        for (i in 1 until pts.size) bres(pts[i - 1][0], pts[i - 1][1], pts[i][0], pts[i][1]) { x, y -> put(x, y, "*", G) }
        pts.forEach { put(it[0], it[1], "o", HI) }
        s.here?.let { val q = toC(Geo.cell(it[0], it[1])); put(q[0], q[1], "●", HI) }

        val p = tp(fs, FG)
        val fm = p.fontMetrics
        val cellW = cwR * fs; val cellH = fm.descent - fm.ascent
        val ox = rl + (rw - cols * cellW) / 2; val oy = rt + (rh - rows * cellH) / 2
        for (y in 0 until rows) for (x in 0 until cols) {
            val ch = chr[y][x] ?: continue
            p.color = col[y][x]
            c.drawText(ch, ox + x * cellW, oy + y * cellH - fm.ascent, p)
        }
    }

    private fun bres(x0: Int, y0: Int, x1: Int, y1: Int, f: (Int, Int) -> Unit) {
        var x = x0; var y = y0
        val dx = Math.abs(x1 - x0); val dy = -Math.abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
        var e = dx + dy
        while (true) {
            f(x, y); if (x == x1 && y == y1) break
            val e2 = 2 * e
            if (e2 >= dy) { e += dy; x += sx }
            if (e2 <= dx) { e += dx; y += sy }
        }
    }
}
