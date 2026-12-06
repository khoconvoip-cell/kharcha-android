package com.mdhossain.kharcha

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CrashActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_REPORT = "report"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reportView = TextView(this).apply {
            text = intent.getStringExtra(EXTRA_REPORT) ?: "Unknown error"
            textSize = 12f
            setTextColor(android.graphics.Color.parseColor("#202824"))
            setPadding(20, 20, 20, 20)
        }
        val copy = Button(this).apply { text = "Copy crash report" }
        val close = Button(this).apply { text = "Close" }

        val buttons = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            addView(copy, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
            addView(close, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
        }
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.parseColor("#F7F8F5"))
            addView(ScrollView(this@CrashActivity).apply { addView(reportView) },
                android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
            addView(buttons, android.widget.LinearLayout.LayoutParams(-1, -2))
        }
        setContentView(root)

        copy.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Kharcha crash report", reportView.text))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
        close.setOnClickListener { finish() }
    }
}
