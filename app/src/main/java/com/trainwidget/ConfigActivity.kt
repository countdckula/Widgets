package com.trainwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.ViewGroup
import android.widget.*

class ConfigActivity : Activity() {
    private var wid = AppWidgetManager.INVALID_APPWIDGET_ID
    private var results: List<Train> = emptyList()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setResult(RESULT_CANCELED)
        wid = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid) ?: wid
        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad * 2, pad, pad); setBackgroundColor(Color.BLACK) }
        fun tv(s: String, sz: Float, col: Int) = TextView(this).apply { text = s; textSize = sz; setTextColor(col) }
        root.addView(tv("trains widget", 20f, 0xFF3FDC6E.toInt()))
        val calls = tv("RailRadar calls this month: ${Store.calls(this)}", 12f, 0xFF6E6E6E.toInt())
        root.addView(calls)

        val key = EditText(this).apply {
            hint = "RailRadar API key"; setText(Store.key(this@ConfigActivity)); setTextColor(Color.WHITE); setHintTextColor(0xFF6E6E6E.toInt())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; setSingleLine()
        }
        root.addView(key)
        root.addView(Button(this).apply {
            text = "save key"
            setOnClickListener { Store.setKey(this@ConfigActivity, key.text.toString()); Toast.makeText(context, "key saved", Toast.LENGTH_SHORT).show() }
        })

        val q = EditText(this).apply {
            hint = if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) "search train no, name or station" else "(add the widget from the home screen to pick a train)"
            setTextColor(Color.WHITE); setHintTextColor(0xFF6E6E6E.toInt()); setSingleLine(); isEnabled = wid != AppWidgetManager.INVALID_APPWIDGET_ID
        }
        root.addView(q)
        val list = ListView(this)
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        q.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                results = Trains.search(this@ConfigActivity, s?.toString().orEmpty())
                list.adapter = ArrayAdapter(this@ConfigActivity, android.R.layout.simple_list_item_1,
                    results.map { "${it.number}  ${it.name}" + if (it.src.isNotBlank()) "\n${it.src.trim()} > ${it.dst.trim()}" else "" })
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        list.setOnItemClickListener { _, _, i, _ ->
            val t = results[i]
            if (key.text.isNotBlank()) Store.setKey(this, key.text.toString())
            Store.setTrain(this, wid, t.number, t.name)
            Store.setErr(this, t.number, "")
            Widgets.update(this, AppWidgetManager.getInstance(this), wid)
            Refresh.now(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
            finish()
        }
    }
}
