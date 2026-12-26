package org.abolestan.pulsios.remote

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

internal object LocalNetworkAccess {
    private const val REQUIRED_SDK = 37
    const val PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK

    fun isGranted(context: Context): Boolean = Build.VERSION.SDK_INT < REQUIRED_SDK ||
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED
}
