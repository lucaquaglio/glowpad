package com.lucaquaglio.telecomando.feature.remote

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Android 17 (API 37) makes local network access a runtime permission. */
private const val LOCAL_NETWORK_PERMISSION_SDK = 37

internal class LocalNetworkPermission(val granted: Boolean, val request: () -> Unit)

/**
 * Whether the app may talk to the TV, checked on every resume because it can be revoked in Settings while the app
 * is in the background. Asks by itself only once per visit to the screen; after that the user taps Allow.
 */
@Composable
internal fun rememberLocalNetworkPermission(): LocalNetworkPermission {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.hasLocalNetworkPermission()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val request = { launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }
    LifecycleResumeEffect(context) {
        granted = context.hasLocalNetworkPermission()
        if (!granted && !asked) {
            asked = true
            request()
        }
        onPauseOrDispose {}
    }
    return LocalNetworkPermission(granted, request)
}

private fun Context.hasLocalNetworkPermission(): Boolean = Build.VERSION.SDK_INT < LOCAL_NETWORK_PERMISSION_SDK ||
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK) ==
    PackageManager.PERMISSION_GRANTED
