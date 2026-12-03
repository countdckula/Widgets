package com.trainwidget

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Api {
    /** Same call as the web page: GET /v1/trains/{no}/live with a Bearer key. Returns the "data" object as JSON text. */
    fun live(ctx: Context, num: String): String {
        val key = Store.key(ctx)
        if (key.isEmpty()) throw IllegalStateException("Add your RailRadar API key (open the app)")
        val url = URL("https://api.railradar.in/v1/trains/" + URLEncoder.encode(num, "UTF-8") + "/live")
        val c = url.openConnection() as HttpURLConnection
        c.setRequestProperty("Authorization", "Bearer $key")
        c.setRequestProperty("Accept", "application/json")
        c.connectTimeout = 15000
        c.readTimeout = 15000
        Store.bump(ctx)
        val code = c.responseCode
        val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
        val j = try { JSONObject(txt) } catch (e: Exception) { JSONObject() }
        if (code !in 200..299 || (j.has("success") && !j.optBoolean("success", true))) {
            val er = j.optJSONObject("error")
            throw RuntimeException(er?.optString("code")?.ifEmpty { null } ?: er?.optString("message") ?: "HTTP $code")
        }
        return j.getJSONObject("data").toString()
    }
}
