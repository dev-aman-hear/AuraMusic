package com.aman.auramusic.ui.applemusic

internal enum class DeviceAccess(val title: String, val hint: String, val action: String) {
    PERMISSION("Allow audio access", "Aura needs permission to find music on this device.", "Grant access"),
    SCANNING("Scanning for music", "Your songs will appear here.", ""),
    HIDDEN("All music folders are hidden", "Choose which folders to show in your library.", "Review folders"),
    MISSING("Pinned folder unavailable", "Reconnect storage and scan again, or remove this shortcut.", "Scan again"),
    EMPTY("No music found", "Add audio files to your device, then scan again.", "Scan again")
}

internal fun deviceAccess(granted: Boolean, scanning: Boolean, hasIndexedSongs: Boolean, pinned: Boolean = false) = when {
    !granted -> DeviceAccess.PERMISSION
    scanning -> DeviceAccess.SCANNING
    pinned -> DeviceAccess.MISSING
    hasIndexedSongs -> DeviceAccess.HIDDEN
    else -> DeviceAccess.EMPTY
}
