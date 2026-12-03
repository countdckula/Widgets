package com.trainwidget

import android.content.Context

/** Station coordinates + the state-id grid (same data and projection as the web page). */
object Geo {
    const val C = 296
    const val R = 146
    const val LON0 = 68.0
    const val LAT0 = 35.8
    const val DLON = 0.1
    const val DLAT = 0.2
    private const val ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"

    val grid = ByteArray(C * R)
    val stations = HashMap<String, DoubleArray>()
    private var loaded = false

    @Synchronized
    fun load(ctx: Context) {
        if (loaded) return
        val rows = ctx.assets.open("grid.txt").bufferedReader().readText().trim().split("|")
        val re = Regex("([A-Za-z.])(\\d+)")
        rows.forEachIndexed { y, row ->
            if (y >= R) return@forEachIndexed
            var x = 0
            for (m in re.findAll(row)) {
                val n = m.groupValues[2].toInt()
                val ch = m.groupValues[1][0]
                val v = if (ch == '.') 0 else ALPHA.indexOf(ch) + 1
                val end = minOf(C, x + n)
                for (i in x until end) grid[y * C + i] = v.toByte()
                x += n
            }
        }
        ctx.assets.open("stations.txt").bufferedReader().useLines { seq ->
            seq.forEach { l ->
                val p = l.split(",")
                if (p.size >= 3) stations[p[0].uppercase()] = doubleArrayOf(p[1].toDouble(), p[2].toDouble())
            }
        }
        loaded = true
    }

    fun fx(lon: Double) = (lon - LON0) / DLON
    fun fy(lat: Double) = (LAT0 - lat) / DLAT
    fun cell(lat: Double, lon: Double) = intArrayOf(
        fx(lon).toInt().coerceIn(0, C - 1), fy(lat).toInt().coerceIn(0, R - 1)
    )

    private fun line(x0: Int, y0: Int, x1: Int, y1: Int, f: (Int, Int) -> Unit) {
        var x = x0; var y = y0
        val dx = Math.abs(x1 - x0); val dy = -Math.abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
        var e = dx + dy
        while (true) {
            f(x, y)
            if (x == x1 && y == y1) break
            val e2 = 2 * e
            if (e2 >= dy) { e += dy; x += sx }
            if (e2 <= dx) { e += dx; y += sy }
        }
    }

    private fun near(x: Int, y: Int): Int {
        val v = grid[y * C + x].toInt()
        if (v != 0) return v
        for (r in 1..6) for (dy in -r..r) for (dx in -r..r) {
            if (maxOf(Math.abs(dx), Math.abs(dy)) != r) continue
            val xx = x + dx; val yy = y + dy
            if (xx in 0 until C && yy in 0 until R && grid[yy * C + xx].toInt() != 0) return grid[yy * C + xx].toInt()
        }
        return 0
    }

    /** States the route touches: the state at each station plus states crossed between stations. */
    fun covered(fp: List<IntArray>): BooleanArray {
        val cv = BooleanArray(64)
        fp.forEachIndexed { i, p ->
            if (i > 0) {
                val q = fp[i - 1]
                var prev = 0; var run = 0
                line(q[0], q[1], p[0], p[1]) { x, y ->
                    val v = grid[y * C + x].toInt()
                    if (v != 0 && v == prev) run++ else { prev = v; run = 1 }
                    if (v != 0 && run == 2) cv[v] = true
                }
            }
            val n = near(p[0], p[1]); if (n > 0) cv[n] = true
        }
        return cv
    }
}
