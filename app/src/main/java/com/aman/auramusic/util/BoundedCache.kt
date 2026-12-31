package com.aman.auramusic.util

internal class BoundedCache<K : Any, V : Any>(capacity: Int) {
    init { require(capacity > 0) }

    private val entries = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?) = size > capacity
    }

    @Synchronized operator fun get(key: K): V? = entries[key]
    @Synchronized operator fun set(key: K, value: V) { entries[key] = value }
    @Synchronized fun remove(key: K): V? = entries.remove(key)
}
