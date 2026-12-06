package com.msz.helper

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class HelperActivity : Activity() {

    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.h_title)
            textSize = 17f
        })
        statusView = TextView(this).apply {
            textSize = 16f
            setPadding(0, pad, 0, pad)
        }
        root.addView(statusView)
        root.addView(Button(this).apply {
            text = getString(R.string.h_perm_btn)
            setOnClickListener { requestPermissions(requiredPermissions(), 1) }
        })
        root.addView(Button(this).apply {
            text = getString(R.string.h_a11y_btn)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.h_legal)
            textSize = 13f
            setPadding(0, pad, 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun requiredPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG
        )
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        return list.toTypedArray()
    }

    private fun refresh() {
        fun line(ok: Boolean, label: Int) = (if (ok) "✓ " else "✗ ") + getString(label)
        statusView.text = listOf(
            line(HelperStatus.granted(this, Manifest.permission.RECORD_AUDIO), R.string.s_mic),
            line(HelperStatus.granted(this, Manifest.permission.READ_PHONE_STATE), R.string.s_phone),
            line(HelperStatus.granted(this, Manifest.permission.READ_CONTACTS), R.string.s_contacts),
            line(HelperStatus.accessibilityEnabled(this), R.string.s_a11y)
        ).joinToString("\n")
    }
}
