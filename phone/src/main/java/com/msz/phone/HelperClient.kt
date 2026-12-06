package com.msz.phone

import android.content.Context
import android.net.Uri
import android.os.Bundle

data class Rec(val name: String, val size: Long, val modified: Long)

/** Talks to MSZ Helper's content provider. All calls are safe: failures return null/empty. */
object HelperClient {
    private const val AUTHORITY = "com.msz.helper.provider"
    private val BASE: Uri = Uri.parse("content://$AUTHORITY/recordings")

    const val K_AUTO = "auto"
    const val K_SOURCE = "source"
    const val K_ONLY_UNKNOWN = "only_unknown"
    const val K_SPEAKER = "speaker"
    const val K_DAYS = "days"

    fun fileUri(name: String): Uri = BASE.buildUpon().appendPath(name).build()

    fun isInstalled(ctx: Context): Boolean {
        var client: android.content.ContentProviderClient? = null
        return try {
            client = ctx.contentResolver.acquireContentProviderClient(AUTHORITY)
            client != null
        } catch (_: Exception) {
            false
        } finally {
            client?.close()
        }
    }

    fun call(ctx: Context, method: String, extras: Bundle? = null): Bundle? = try {
        ctx.contentResolver.call(BASE, method, null, extras)
    } catch (_: Exception) {
        null
    }

    fun list(ctx: Context): List<Rec> {
        val out = mutableListOf<Rec>()
        try {
            ctx.contentResolver.query(BASE, null, null, null, null)?.use { c ->
                val iName = c.getColumnIndexOrThrow("name")
                val iSize = c.getColumnIndexOrThrow("size")
                val iMod = c.getColumnIndexOrThrow("modified")
                while (c.moveToNext()) {
                    out += Rec(c.getString(iName), c.getLong(iSize), c.getLong(iMod))
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun delete(ctx: Context, name: String): Boolean = try {
        ctx.contentResolver.delete(fileUri(name), null, null) > 0
    } catch (_: Exception) {
        false
    }
}
