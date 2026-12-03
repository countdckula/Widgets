package com.trainwidget

import android.content.Context

data class Train(val number: String, val name: String, val src: String, val dst: String) {
    val hay = "$number $name $src $dst".lowercase()
}

object Trains {
    private var all: List<Train>? = null

    private fun load(ctx: Context): List<Train> = all ?: ctx.assets.open("trains.txt").bufferedReader().useLines { seq ->
        seq.filter { it.isNotBlank() }.map {
            val p = it.split("|")
            // number|name|sourceName|fc|destName|tc  (hay also includes the station codes)
            Train(p[0], p.getOrElse(1) { "" }, p.getOrElse(2) { "" } + " " + p.getOrElse(3) { "" },
                p.getOrElse(4) { "" } + " " + p.getOrElse(5) { "" })
        }.toList()
    }.also { all = it }

    fun search(ctx: Context, query: String): List<Train> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val terms = q.split(Regex("\\s+"))
        val hits = load(ctx).filter { t -> terms.all { t.hay.contains(it) } }
            .sortedWith(compareBy({ if (it.number.startsWith(q)) 0 else if (it.name.lowercase().startsWith(q)) 1 else 2 }, { it.number }))
            .take(15).toMutableList()
        if (Regex("\\d{5}").matches(q) && hits.none { it.number == q }) hits.add(Train(q, "train $q", "", ""))
        return hits
    }
}
