package com.msz.helper

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Read-only access to recordings for MSZ Phone.
 * Protected by a signature permission, so only apps signed with the same key can use it.
 *
 *   content://com.msz.helper.provider/recordings          -> list
 *   content://com.msz.helper.provider/recordings/<name>   -> open (read) / delete
 */
class RecordingsProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    private fun fileFor(uri: Uri): File? {
        val ctx = context ?: return null
        val seg = uri.pathSegments
        if (seg.size != 2 || seg[0] != "recordings") return null
        val dir = Storage.dir(ctx).canonicalFile
        val f = File(dir, seg[1]).canonicalFile
        return if (f.parentFile == dir && f.name.endsWith(".m4a")) f else null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val ctx = context ?: return null
        val cursor = MatrixCursor(arrayOf("name", "size", "modified"))
        Storage.dir(ctx)
            .listFiles { f -> f.isFile && f.name.endsWith(".m4a") }
            ?.sortedByDescending { it.lastModified() }
            ?.forEach { cursor.addRow(listOf<Any>(it.name, it.length(), it.lastModified())) }
        return cursor
    }

    @Throws(FileNotFoundException::class)
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (mode != "r") throw SecurityException("Read-only")
        val f = fileFor(uri) ?: throw FileNotFoundException(uri.toString())
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val f = fileFor(uri) ?: return 0
        return if (f.delete()) 1 else 0
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        return when (method) {
            "get_settings" -> MszSettings(ctx).toBundle()
            "set_settings" -> {
                extras?.let { MszSettings(ctx).update(it) }
                Bundle()
            }
            "status" -> HelperStatus.toBundle(ctx)
            else -> null
        }
    }

    override fun getType(uri: Uri): String? = "audio/mp4"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?
    ): Int = 0
}
