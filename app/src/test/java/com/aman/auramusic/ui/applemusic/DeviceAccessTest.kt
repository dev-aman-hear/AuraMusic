package com.aman.auramusic.ui.applemusic

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceAccessTest {
    @Test fun permissionAndScanningTakePriorityOverCachedData() {
        assertEquals(DeviceAccess.PERMISSION, deviceAccess(false, true, true, true))
        assertEquals(DeviceAccess.SCANNING, deviceAccess(true, true, true, true))
    }

    @Test fun emptyLibraryDistinguishesHiddenFoldersFromMissingStorage() {
        assertEquals(DeviceAccess.HIDDEN, deviceAccess(true, false, true))
        assertEquals(DeviceAccess.EMPTY, deviceAccess(true, false, false))
        assertEquals(DeviceAccess.MISSING, deviceAccess(true, false, true, true))
        assertEquals(DeviceAccess.MISSING, deviceAccess(true, false, false, true))
    }
}
