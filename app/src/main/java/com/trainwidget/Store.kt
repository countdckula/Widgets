package com.trainwidget

import android.content.Context
import java.util.Calendar

object Store {
    private fun p(c: Context) = c.getSharedPreferences("tw", Context.MODE_PRIVATE)
    fun key(c: Context) = p(c).getString("key", "") ?: ""
    fun setKey(c: Context, k: String) = p(c).edit().putString("key", k.trim()).apply()
    fun train(c: Context, id: Int): Pair<String, String>? {
        val n = p(c).getString("n$id", null) ?: return null
        return n to (p(c).getString("nm$id", "") ?: "")
    }
    fun setTrain(c: Context, id: Int, num: String, name: String) =
        p(c).edit().putString("n$id", num).putString("nm$id", name).apply()
    fun delete(c: Context, id: Int) = p(c).edit().remove("n$id").remove("nm$id").apply()
    fun cache(c: Context, num: String): Pair<Long, String>? {
        val j = p(c).getString("c$num", null) ?: return null
        return p(c).getLong("t$num", 0L) to j
    }
    fun setCache(c: Context, num: String, json: String) =
        p(c).edit().putString("c$num", json).putLong("t$num", System.currentTimeMillis()).apply()
    fun busy(c: Context) = p(c).getBoolean("busy", false)
    fun setBusy(c: Context, b: Boolean) = p(c).edit().putBoolean("busy", b).apply()
    fun err(c: Context, num: String) = p(c).getString("e$num", "") ?: ""
    fun setErr(c: Context, num: String, e: String) = p(c).edit().putString("e$num", e).apply()
    private fun month(): String { val k = Calendar.getInstance(); return "calls${k.get(Calendar.YEAR)}${k.get(Calendar.MONTH)}" }
    fun calls(c: Context) = p(c).getInt(month(), 0)
    fun bump(c: Context) = p(c).edit().putInt(month(), calls(c) + 1).apply()
}
