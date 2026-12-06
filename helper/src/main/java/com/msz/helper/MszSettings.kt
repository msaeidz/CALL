package com.msz.helper

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import java.io.File

/** Settings shared with MSZ Phone through [RecordingsProvider]. */
class MszSettings(ctx: Context) {
    private val p = ctx.applicationContext
        .getSharedPreferences("msz_settings", Context.MODE_PRIVATE)

    var autoRecord: Boolean
        get() = p.getBoolean(K_AUTO, true)
        set(v) { p.edit().putBoolean(K_AUTO, v).apply() }

    /** MediaRecorder.AudioSource value. 6 = VOICE_RECOGNITION. */
    var audioSource: Int
        get() = p.getInt(K_SOURCE, 6)
        set(v) { p.edit().putInt(K_SOURCE, v).apply() }

    var onlyUnknown: Boolean
        get() = p.getBoolean(K_ONLY_UNKNOWN, false)
        set(v) { p.edit().putBoolean(K_ONLY_UNKNOWN, v).apply() }

    var forceSpeaker: Boolean
        get() = p.getBoolean(K_SPEAKER, false)
        set(v) { p.edit().putBoolean(K_SPEAKER, v).apply() }

    /** 0 = never delete automatically. */
    var autoDeleteDays: Int
        get() = p.getInt(K_DAYS, 0)
        set(v) { p.edit().putInt(K_DAYS, v.coerceIn(0, 3650)).apply() }

    fun toBundle(): Bundle = Bundle().apply {
        putBoolean(K_AUTO, autoRecord)
        putInt(K_SOURCE, audioSource)
        putBoolean(K_ONLY_UNKNOWN, onlyUnknown)
        putBoolean(K_SPEAKER, forceSpeaker)
        putInt(K_DAYS, autoDeleteDays)
    }

    fun update(b: Bundle) {
        if (b.containsKey(K_AUTO)) autoRecord = b.getBoolean(K_AUTO)
        if (b.containsKey(K_SOURCE)) audioSource = b.getInt(K_SOURCE)
        if (b.containsKey(K_ONLY_UNKNOWN)) onlyUnknown = b.getBoolean(K_ONLY_UNKNOWN)
        if (b.containsKey(K_SPEAKER)) forceSpeaker = b.getBoolean(K_SPEAKER)
        if (b.containsKey(K_DAYS)) autoDeleteDays = b.getInt(K_DAYS)
    }

    companion object {
        const val K_AUTO = "auto"
        const val K_SOURCE = "source"
        const val K_ONLY_UNKNOWN = "only_unknown"
        const val K_SPEAKER = "speaker"
        const val K_DAYS = "days"
    }
}

object Storage {
    /** Private internal storage: no other app can read it except through the provider. */
    fun dir(ctx: Context): File {
        val d = File(ctx.filesDir, "recordings")
        d.mkdirs()
        return d
    }
}

object HelperStatus {
    fun granted(ctx: Context, perm: String): Boolean =
        ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    fun accessibilityEnabled(ctx: Context): Boolean {
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val cn = ComponentName(ctx, CallRecorderService::class.java)
        val full = cn.flattenToString()
        val short = cn.flattenToShortString()
        return enabled.split(':').any { it.equals(full, true) || it.equals(short, true) }
    }

    fun toBundle(ctx: Context): Bundle = Bundle().apply {
        putBoolean("mic", granted(ctx, Manifest.permission.RECORD_AUDIO))
        putBoolean("phone", granted(ctx, Manifest.permission.READ_PHONE_STATE))
        putBoolean("contacts", granted(ctx, Manifest.permission.READ_CONTACTS))
        putBoolean("a11y", accessibilityEnabled(ctx))
    }
}
