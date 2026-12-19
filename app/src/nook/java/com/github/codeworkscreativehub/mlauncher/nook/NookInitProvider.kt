package com.github.codeworkscreativehub.mlauncher.nook

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri

/**
 * nook's entry point. Registered only in the nook flavor's manifest, so upstream code
 * needs no hook: Android starts it with the app process, after upstream's own provider.
 */
class NookInitProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val context = context?.applicationContext ?: return false
        NookTheme.applyOnFirstRun(context)
        NookDefaults.applyOnFirstRun(context)
        (context as? android.app.Application)?.let { NookFragments.register(it) }
        return true
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun getType(uri: Uri): String? = null
}
