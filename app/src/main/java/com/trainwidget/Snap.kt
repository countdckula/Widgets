package com.trainwidget

import org.json.JSONObject
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class Stop(val name: String, val time: String)

data class Snap(
    val status: String,
    val live: Boolean,
    val delay: Int?,
    val prev: Stop?,
    val cur: Stop,
    val curIsStation: Boolean,
    val next: Stop?,
    val route: List<DoubleArray>,   // lat,lon of every route station that has coordinates, in order
    val here: DoubleArray?,         // lat,lon of the train
) {
    companion object {
        private class R(val seq: Int, val halt: Boolean, val code: String, val name: String, val status: String, val raw: String?)

        private val HM = DateTimeFormatter.ofPattern("HH:mm")

        fun fmt(raw: String?): String {
            if (raw.isNullOrEmpty()) return "--:--"
            return try {
                OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault()).format(HM)
            } catch (e: Exception) {
                try { LocalDateTime.parse(raw).format(HM) } catch (e2: Exception) { "--:--" }
            }
        }

        fun parse(json: String): Snap {
            val d = JSONObject(json)
            val loc = d.optJSONObject("currentLocation") ?: JSONObject()
            val arr = d.optJSONArray("route")
            val rs = ArrayList<R>()
            if (arr != null) for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                val raw = listOf("actualArrival", "actualDeparture", "scheduledArrival", "scheduledDeparture")
                    .firstNotNullOfOrNull { k -> s.optString(k, "").ifEmpty { null }.takeIf { !s.isNull(k) } }
                rs.add(R(s.optInt("sequence", -1), s.optBoolean("isHalt", true), s.optString("stationCode", ""),
                    s.optString("stationName", ""), s.optString("status", "").lowercase(), raw))
            }
            val halts = rs.filter { it.halt }.ifEmpty { rs }
            fun stop(r: R?) = r?.let { Stop(it.name.ifEmpty { it.code }, fmt(it.raw)) }

            val curCode = loc.optString("stationCode", "")
            val curSeq = if (loc.isNull("sequence")) -1 else loc.optInt("sequence", -1)
            val idx = halts.indexOfFirst { (curSeq >= 0 && it.seq == curSeq) || (curCode.isNotEmpty() && it.code == curCode) }

            val prev: Stop?; val cur: Stop; val next: Stop?; val atStation: Boolean
            if (idx >= 0) {
                atStation = true
                prev = stop(halts.getOrNull(idx - 1)); cur = stop(halts[idx])!!; next = stop(halts.getOrNull(idx + 1))
            } else {
                atStation = false
                val prevCode = d.optJSONObject("previousHalt")?.optString("stationCode", "") ?: ""
                var pi = halts.indexOfFirst { it.code == prevCode && prevCode.isNotEmpty() }
                if (pi < 0) pi = halts.indexOfLast { it.status in listOf("arrived", "departed", "passed") }
                prev = stop(halts.getOrNull(pi))
                val nn = d.optJSONObject("nextHalt")?.optString("stationName", "") ?: ""
                val nr = halts.getOrNull(pi + 1)
                next = if (nr != null) stop(nr) else if (nn.isNotEmpty()) Stop(nn, "--:--") else null
                cur = Stop("En route", loc.optString("stationName", "").ifEmpty { "between stops" })
            }

            val pts = rs.mapNotNull { Geo.stations[it.code.uppercase()] }
            val here: DoubleArray? =
                if (!loc.isNull("latitude") && !loc.isNull("longitude") && loc.optString("latitude").isNotEmpty())
                    doubleArrayOf(loc.optDouble("latitude"), loc.optDouble("longitude"))
                else Geo.stations[curCode.uppercase()]

            return Snap(
                d.optString("status", "unknown").lowercase(), d.optBoolean("isLive", false),
                if (d.isNull("delayMinutes")) null else d.optInt("delayMinutes"),
                prev, cur, atStation, next, pts, here
            )
        }
    }
}
