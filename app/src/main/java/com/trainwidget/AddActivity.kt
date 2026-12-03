package com.trainwidget

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.*

/** Widgets can't hold a text field, so the [+] button opens this small popup: type amount, press enter, done. */
class AddActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        val pad = (18 * resources.displayMetrics.density).toInt()
        val mono = Typeface.MONOSPACE
        val green = 0xFF3FDC6E.toInt(); val dim = 0xFF6E6E6E.toInt()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad); setBackgroundColor(Color.BLACK) }
        root.addView(TextView(this).apply { text = "petrol · today"; textSize = 14f; setTextColor(green); typeface = Typeface.create(mono, Typeface.BOLD) })
        val tot = Petrol.all(this).sumOf { it.amt }
        root.addView(TextView(this).apply { text = "total so far ${PetrolWidget.money(tot)}"; textSize = 11f; setTextColor(dim); typeface = mono })

        val et = EditText(this).apply {
            hint = "amount in ₹"; setHintTextColor(dim); setTextColor(Color.WHITE); typeface = mono; textSize = 18f
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            imeOptions = EditorInfo.IME_ACTION_DONE; setSingleLine(); requestFocus()
        }
        root.addView(et)

        fun save() {
            val v = et.text.toString().toDoubleOrNull()
            if (v == null || v <= 0) { et.error = "enter an amount"; return }
            Petrol.add(this, v); Petrol.updateAll(this); finish()
        }
        et.setOnEditorActionListener { _, action, ev ->
            if (action == EditorInfo.IME_ACTION_DONE || (ev?.keyCode == KeyEvent.KEYCODE_ENTER && ev.action == KeyEvent.ACTION_DOWN)) { save(); true } else false
        }
        root.addView(Button(this).apply { text = "save"; setOnClickListener { save() } })
        root.addView(Button(this).apply {
            text = "undo last entry"
            setOnClickListener { Petrol.undo(this@AddActivity); Petrol.updateAll(this@AddActivity); finish() }
        })
        setContentView(root)
    }
}
