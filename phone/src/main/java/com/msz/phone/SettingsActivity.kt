package com.msz.phone

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    // MediaRecorder.AudioSource values: VOICE_RECOGNITION, VOICE_COMMUNICATION, MIC, UNPROCESSED, VOICE_CALL
    private val sourceValues = intArrayOf(6, 7, 1, 9, 4)

    private lateinit var auto: CheckBox
    private lateinit var source: Spinner
    private lateinit var filter: Spinner
    private lateinit var speaker: CheckBox
    private lateinit var days: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun label(res: Int) = TextView(this).apply {
            text = getString(res)
            textSize = 14f
            setPadding(0, pad, 0, 0)
        }

        auto = CheckBox(this).apply { text = getString(R.string.st_auto) }
        root.addView(auto)

        root.addView(label(R.string.st_source))
        source = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@SettingsActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf(
                    getString(R.string.src_vrec),
                    getString(R.string.src_vcomm),
                    getString(R.string.src_mic),
                    getString(R.string.src_unproc),
                    getString(R.string.src_vcall)
                )
            )
        }
        root.addView(source)

        root.addView(label(R.string.st_filter))
        filter = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@SettingsActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf(getString(R.string.filter_all), getString(R.string.filter_unknown))
            )
        }
        root.addView(filter)

        speaker = CheckBox(this).apply {
            text = getString(R.string.st_speaker)
            setPadding(0, pad, 0, 0)
        }
        root.addView(speaker)

        root.addView(label(R.string.st_days))
        days = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER }
        root.addView(days)

        root.addView(Button(this).apply {
            text = getString(R.string.st_save)
            setOnClickListener { save() }
        })

        setContentView(ScrollView(this).apply { addView(root) })
        load()
    }

    private fun load() {
        Thread {
            val s = HelperClient.call(this, "get_settings")
            runOnUiThread {
                if (s == null) {
                    Toast.makeText(this, R.string.no_access, Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                auto.isChecked = s.getBoolean(HelperClient.K_AUTO, true)
                val idx = sourceValues.indexOf(s.getInt(HelperClient.K_SOURCE, 6))
                source.setSelection(if (idx >= 0) idx else 0)
                filter.setSelection(if (s.getBoolean(HelperClient.K_ONLY_UNKNOWN, false)) 1 else 0)
                speaker.isChecked = s.getBoolean(HelperClient.K_SPEAKER, false)
                days.setText(s.getInt(HelperClient.K_DAYS, 0).toString())
            }
        }.start()
    }

    private fun save() {
        val b = Bundle().apply {
            putBoolean(HelperClient.K_AUTO, auto.isChecked)
            putInt(HelperClient.K_SOURCE, sourceValues[source.selectedItemPosition])
            putBoolean(HelperClient.K_ONLY_UNKNOWN, filter.selectedItemPosition == 1)
            putBoolean(HelperClient.K_SPEAKER, speaker.isChecked)
            putInt(HelperClient.K_DAYS, days.text.toString().toIntOrNull() ?: 0)
        }
        Thread {
            val ok = HelperClient.call(this, "set_settings", b) != null
            runOnUiThread {
                Toast.makeText(
                    this,
                    if (ok) R.string.saved else R.string.no_access,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }.start()
    }
}
