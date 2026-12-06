package com.msz.helper

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Accessibility service that watches the call state and records through the microphone.
 * It never reads screen content (see res/xml/accessibility_config.xml).
 */
@Suppress("DEPRECATION")
class CallRecorderService : AccessibilityService() {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var lastState = TelephonyManager.EXTRA_STATE_IDLE
    private var wasRinging = false
    private var number: String? = null
    private var speakerForced = false
    private var speakerBefore = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            val n = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            if (!n.isNullOrBlank()) number = n
            onCallState(state)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        stopRecording()
        super.onDestroy()
    }

    private fun onCallState(state: String) {
        if (state == lastState) return
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> wasRinging = true
            TelephonyManager.EXTRA_STATE_OFFHOOK -> startRecording()
            TelephonyManager.EXTRA_STATE_IDLE -> {
                stopRecording()
                wasRinging = false
                number = null
            }
        }
        lastState = state
    }

    private fun startRecording() {
        if (recorder != null) return
        val s = MszSettings(this)
        if (!s.autoRecord) return
        if (!HelperStatus.granted(this, Manifest.permission.RECORD_AUDIO)) return
        if (s.onlyUnknown && isInContacts(number)) return

        val file = File(Storage.dir(this), buildName())

        if (s.forceSpeaker) {
            val am = getSystemService(AudioManager::class.java)
            speakerBefore = am.isSpeakerphoneOn
            am.isSpeakerphoneOn = true
            speakerForced = true
        }

        val started = tryStart(s.audioSource, file) ||
            (s.audioSource != MediaRecorder.AudioSource.MIC &&
                tryStart(MediaRecorder.AudioSource.MIC, file))

        if (!started) {
            file.delete()
            restoreSpeaker()
            return
        }
        currentFile = file
        showNotification()
    }

    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()

    private fun tryStart(source: Int, file: File): Boolean {
        val mr = newRecorder()
        return try {
            mr.setAudioSource(source)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(128_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            true
        } catch (e: Exception) {
            try { mr.release() } catch (_: Exception) {}
            false
        }
    }

    private fun stopRecording() {
        val mr = recorder ?: return
        recorder = null
        try {
            mr.stop()
        } catch (_: RuntimeException) {
            currentFile?.delete()
        }
        try { mr.release() } catch (_: Exception) {}
        currentFile?.let { if (it.exists() && it.length() < 2048) it.delete() }
        currentFile = null
        restoreSpeaker()
        getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        purgeOld()
    }

    private fun restoreSpeaker() {
        if (!speakerForced) return
        getSystemService(AudioManager::class.java).isSpeakerphoneOn = speakerBefore
        speakerForced = false
    }

    private fun purgeOld() {
        val days = MszSettings(this).autoDeleteDays
        if (days <= 0) return
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        Storage.dir(this).listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun buildName(): String {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dir = if (wasRinging) "in" else "out"
        val num = number
            ?.filter { it.isDigit() || it == '+' }
            ?.takeIf { it.isNotEmpty() }
            ?: "unknown"
        return "${ts}_${dir}_$num.m4a"
    }

    private fun isInContacts(n: String?): Boolean {
        if (n.isNullOrBlank()) return false
        if (!HelperStatus.granted(this, Manifest.permission.READ_CONTACTS)) return false
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(n))
        contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
            ?.use { return it.count > 0 }
        return false
    }

    private fun showNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.notif_title))
            .setOngoing(true)
            .build()
        nm.notify(NOTIF_ID, n)
    }

    companion object {
        private const val CHANNEL = "msz_recording"
        private const val NOTIF_ID = 1
    }
}
