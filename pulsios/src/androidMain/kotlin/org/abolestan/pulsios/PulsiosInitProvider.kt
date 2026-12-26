package org.abolestan.pulsios

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import org.abolestan.pulsios.platform.InspectorContext

/**
 * Starts Pulsios with the app, in the main process. It is declared by the library's manifest, so do not create it.
 * It also adds the launcher shortcut and shows the notification of recent requests.
 *
 * The library declares the `INTERNET`, `ACCESS_LOCAL_NETWORK` and `POST_NOTIFICATIONS` permissions. It does not ask for
 * `POST_NOTIFICATIONS`: on Android 13 and newer the notification appears only if your app has been granted it.
 * `ACCESS_LOCAL_NETWORK` (Android 17 and newer) is asked from the inspector settings.
 */
class PulsiosInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        val application = context?.applicationContext ?: return false
        InspectorContext.application = application
        Pulsios.start()
        AndroidEntryPoints(application).register()
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
