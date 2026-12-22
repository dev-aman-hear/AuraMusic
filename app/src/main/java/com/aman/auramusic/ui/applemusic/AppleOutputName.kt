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
internal fun rememberAppleOutputName(): String {
    val context = LocalContext.current.applicationContext
    var label by remember { mutableStateOf("Phone Speaker") }
    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT >= 30) {
            val router = MediaRouter2.getInstance(context)
            fun refresh() {
                val route = router.systemController.selectedRoutes.firstOrNull()
                label = when (route?.type) {
                    null, MediaRoute2Info.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
                    MediaRoute2Info.TYPE_WIRED_HEADSET, MediaRoute2Info.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                    else -> route.name.toString().let { name ->
                        if (name.equals("Phone", ignoreCase = true)) "Phone Speaker" else name.ifBlank { "Audio output" }
                    }
                }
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
                label = if (route == router.defaultRoute) "Phone Speaker" else route.name.toString()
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
    return label
}
