package com.msz.phone

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private lateinit var emptyView: TextView
    private lateinit var listView: ListView
    private val items = mutableListOf<Rec>()
    private val adapter = RecAdapter()

    private var player: MediaPlayer? = null
    private var pfd: ParcelFileDescriptor? = null
    private var playingName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        File(cacheDir, "share").deleteRecursively()
        val pad = dp(12)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun btn(label: Int, action: () -> Unit) = Button(this).apply {
            text = getString(label)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        buttons.addView(btn(R.string.btn_a11y) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        buttons.addView(btn(R.string.btn_settings) {
            startActivity(Intent(this, SettingsActivity::class.java))
        })
        buttons.addView(btn(R.string.btn_refresh) { refresh() })
        root.addView(buttons)

        statusView = TextView(this).apply {
            textSize = 14f
            setPadding(0, pad, 0, pad)
        }
        root.addView(statusView)

        emptyView = TextView(this).apply {
            text = getString(R.string.empty)
            textSize = 16f
            setPadding(0, pad, 0, pad)
            visibility = View.GONE
        }
        root.addView(emptyView)

        listView = ListView(this).apply {
            this.adapter = this@MainActivity.adapter
            setOnItemClickListener { _, _, pos, _ -> togglePlay(items[pos].name) }
            setOnItemLongClickListener { _, _, pos, _ -> showMenu(items[pos]); true }
        }
        root.addView(
            listView,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        root.addView(TextView(this).apply {
            text = getString(R.string.legal)
            textSize = 12f
            setPadding(0, pad, 0, 0)
        })
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onPause() {
        stopPlayback()
        super.onPause()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun refresh() {
        val ctx: Context = this
        Thread {
            val installed = HelperClient.isInstalled(ctx)
            val status = if (installed) HelperClient.call(ctx, "status") else null
            val recs = if (installed && status != null) HelperClient.list(ctx) else emptyList()
            runOnUiThread {
                statusView.text = when {
                    !installed -> getString(R.string.no_helper)
                    status == null -> getString(R.string.no_access)
                    else -> listOf(
                        mark(status.getBoolean("mic")) + getString(R.string.p_mic),
                        mark(status.getBoolean("phone")) + getString(R.string.p_phone),
                        mark(status.getBoolean("a11y")) + getString(R.string.p_a11y)
                    ).joinToString("\n")
                }
                items.clear()
                items.addAll(recs)
                adapter.notifyDataSetChanged()
                emptyView.visibility =
                    if (items.isEmpty() && installed && status != null) View.VISIBLE else View.GONE
            }
        }.start()
    }

    private fun mark(ok: Boolean) = if (ok) "✓ " else "✗ "

    // ---- playback ----

    private fun togglePlay(name: String) {
        if (playingName == name) {
            stopPlayback()
            adapter.notifyDataSetChanged()
            return
        }
        stopPlayback()
        var fd: ParcelFileDescriptor? = null
        try {
            fd = contentResolver.openFileDescriptor(HelperClient.fileUri(name), "r") ?: return
            val mp = MediaPlayer()
            mp.setDataSource(fd.fileDescriptor)
            mp.setOnCompletionListener {
                stopPlayback()
                adapter.notifyDataSetChanged()
            }
            mp.prepare()
            mp.start()
            player = mp
            pfd = fd
            playingName = name
        } catch (e: Exception) {
            try { fd?.close() } catch (_: Exception) {}
            Toast.makeText(this, R.string.play_failed, Toast.LENGTH_SHORT).show()
        }
        adapter.notifyDataSetChanged()
    }

    private fun stopPlayback() {
        try { player?.release() } catch (_: Exception) {}
        try { pfd?.close() } catch (_: Exception) {}
        player = null
        pfd = null
        playingName = null
    }

    // ---- share / delete ----

    private fun showMenu(rec: Rec) {
        AlertDialog.Builder(this)
            .setItems(arrayOf(getString(R.string.share), getString(R.string.delete))) { _, which ->
                if (which == 0) share(rec.name) else confirmDelete(rec.name)
            }
            .show()
    }

    private fun confirmDelete(name: String) {
        AlertDialog.Builder(this)
            .setMessage(R.string.delete_confirm)
            .setPositiveButton(R.string.delete) { _, _ ->
                if (playingName == name) stopPlayback()
                HelperClient.delete(this, name)
                refresh()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun share(name: String) {
        try {
            val dir = File(cacheDir, "share").apply { mkdirs() }
            val f = File(dir, name)
            contentResolver.openInputStream(HelperClient.fileUri(name))?.use { input ->
                f.outputStream().use { input.copyTo(it) }
            }
            val uri = FileProvider.getUriForFile(this, "com.msz.phone.fileprovider", f)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "audio/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, getString(R.string.share)))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.play_failed, Toast.LENGTH_SHORT).show()
        }
    }

    // ---- list adapter ----

    private inner class RecAdapter : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val rec = items[position]
            val row = (convertView as? LinearLayout) ?: LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(10), dp(8), dp(10))
                addView(TextView(context).apply { textSize = 16f })
                addView(TextView(context).apply { textSize = 12f })
            }
            val title = row.getChildAt(0) as TextView
            val sub = row.getChildAt(1) as TextView

            val parts = rec.name.removeSuffix(".m4a").split("_")
            val dir = if (parts.getOrNull(2) == "in") getString(R.string.dir_in) else getString(R.string.dir_out)
            val num = parts.getOrNull(3)?.takeIf { it != "unknown" } ?: getString(R.string.unknown_num)
            val playing = rec.name == playingName

            title.text = (if (playing) "⏸ " else "▶ ") + dir + " • " + num
            sub.text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(rec.modified)) + " • " + (rec.size / 1024) + " KB"
            return row
        }
    }
}
