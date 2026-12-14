package com.priyanshu.starshipkeyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(android.graphics.Color.rgb(5, 12, 25))
        }
        val title = TextView(this).apply {
            text = "STARSHIP KEYBOARD"
            textSize = 25f
            setTextColor(android.graphics.Color.rgb(100, 220, 255))
        }
        val info = TextView(this).apply {
            text = "A spaceship-inspired keyboard for your phone. Enable it, then choose it as your default keyboard. Your typing stays on-device in this first version."
            textSize = 16f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(0, pad, 0, pad)
        }
        val enable = Button(this).apply {
            text = "1. Enable Starship Keyboard"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        }
        val choose = Button(this).apply {
            text = "2. Choose Starship Keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        }
        root.addView(title)
        root.addView(info)
        root.addView(enable)
        root.addView(choose)
        setContentView(root)
    }
}
