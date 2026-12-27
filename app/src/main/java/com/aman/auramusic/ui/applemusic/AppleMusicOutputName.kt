package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.media.MediaRoute2Info
import android.media.MediaRouter
import android.media.MediaRouter2
import android.os.Build
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** Follow the selected media route, even when several devices are connected. */
@Composable
internal fun rememberAppleOutputName(): String = rememberAppleOutput().label

internal data class AppleOutput(val id: Int?,val label: String,val type: Int)

@Composable
internal fun rememberAppleOutput(): AppleOutput {
    val context = LocalContext.current.applicationContext
    val manager by com.aman.auramusic.online.player.OnlinePlaybackManagerHolder.instanceFlow.collectAsState()
    val fallback = rememberSystemOutput()
    return produceState(fallback, manager, fallback) {
        while (true) {
            val info = manager?.activeOutput()
            value = if (info != null) {
                val name = when (info.type) {
                    android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
                    android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                    android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    android.media.AudioDeviceInfo.TYPE_BLE_HEADSET,
                    android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER -> readBluetoothDisplayName(context, info).ifBlank { "Bluetooth Audio" }
                    else -> info.productName.toString().ifBlank { fallback.label }
                }
                AppleOutput(info.id, name, info.type)
            } else fallback
            kotlinx.coroutines.delay(700)
        }
    }.value
}

@Composable
private fun rememberSystemOutput(): AppleOutput {
    val context = LocalContext.current.applicationContext
    var output by remember {
        mutableStateOf(AppleOutput(null, "Phone Speaker", android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
    }
    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT >= 30) {
            val router = MediaRouter2.getInstance(context)
            fun refresh() {
                val route = router.systemController.selectedRoutes.firstOrNull()
                val label = when (route?.type) {
                    null, MediaRoute2Info.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
                    MediaRoute2Info.TYPE_WIRED_HEADSET, MediaRoute2Info.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                    else -> route.name.toString().let { name ->
                        if (name.equals("Phone", ignoreCase = true)) "Phone Speaker" else name.ifBlank { "Audio output" }
                    }
                }
                val type = route?.type ?: android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                output = AppleOutput(null, label, type)
            }
            val observer = object : MediaRouter2.ControllerCallback() {
                override fun onControllerUpdated(controller: MediaRouter2.RoutingController) = refresh()
            }
            router.registerControllerCallback(context.mainExecutor, observer)
            refresh()
            onDispose { router.unregisterControllerCallback(observer) }
        } else {
            val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as MediaRouter
            val audio = MediaRouter.ROUTE_TYPE_LIVE_AUDIO
            fun refresh() {
                val route = router.getSelectedRoute(audio)
                val isDefault = route == router.defaultRoute
                output = AppleOutput(
                    null,
                    if (isDefault) "Phone Speaker" else route.name.toString(),
                    if (isDefault) android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else 0
                )
            }
            val observer = object : MediaRouter.SimpleCallback() {
                override fun onRouteSelected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) = refresh()
                override fun onRouteChanged(router: MediaRouter, info: MediaRouter.RouteInfo) = refresh()
            }
            router.addCallback(audio, observer)
            refresh()
            onDispose { router.removeCallback(observer) }
        }
    }
    return output
}
