package com.aman.auramusic.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoundedCacheTest {
    @Test fun evictsLeastRecentlyReadAndSupportsReplacingValues() {
        val cache = BoundedCache<String, Int>(2)
        cache["a"] = 1
        cache["b"] = 2
        assertEquals(1, cache["a"])
        cache["c"] = 3
        assertNull(cache["b"])
        cache["a"] = 4
        assertEquals(3, cache["c"])
        assertEquals(4, cache.remove("a"))
        assertNull(cache["a"])
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroCapacity() { BoundedCache<String, Int>(0) }
}
