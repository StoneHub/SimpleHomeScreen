package com.stonecode.simplehomescreen.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconCacheKeyTest {
    @Test
    fun cacheKeyUsesStableUserSerial() {
        assertEquals("com.example/.Main@0", iconCacheKey("com.example/.Main", 0L))
        assertEquals("com.example/.Main@10", iconCacheKey("com.example/.Main", 10L))
    }

    @Test
    fun packageMatchRespectsProfileAndAvoidsPrefixCollisions() {
        val personalMain = iconCacheKey("com.example/.Main", 0L)
        val personalAlt = iconCacheKey("com.example/.ShareActivity", 0L)
        val workMain = iconCacheKey("com.example/.Main", 10L)
        val siblingPackage = iconCacheKey("com.example.pro/.Main", 0L)

        assertTrue(isCacheKeyForPackage(personalMain, "com.example", 0L))
        assertTrue(isCacheKeyForPackage(personalAlt, "com.example", 0L))
        assertFalse(isCacheKeyForPackage(workMain, "com.example", 0L))
        assertFalse(isCacheKeyForPackage(siblingPackage, "com.example", 0L))
        assertTrue(isCacheKeyForPackage(workMain, "com.example", 10L))
        assertTrue("negative userSerial falls back to matching any profile", isCacheKeyForPackage(workMain, "com.example", -1L))
    }

    @Test
    fun versionedIconMemoryDropsStaleInFlightPutAfterEviction() {
        val memory = VersionedIconMemory<String>(maxEntries = 16)
        val key = iconCacheKey("com.example/.Main", 0L)
        val genBeforeEvict = memory.currentGeneration()
        memory.putIfCurrent(key, "v1-icon", genBeforeEvict)
        assertEquals("v1-icon", memory.get(key))

        val inFlightGen = memory.currentGeneration()
        // Package update evicts the package while an older decode is still running.
        memory.evictPackage("com.example", 0L)
        assertEquals(null, memory.get(key))

        // The stale in-flight decode finishes later and must not overwrite the eviction.
        assertFalse(memory.putIfCurrent(key, "stale-v1-icon", inFlightGen))
        assertEquals(null, memory.get(key))

        // A fresh decode started after eviction succeeds.
        val freshGen = memory.currentGeneration()
        assertTrue(memory.putIfCurrent(key, "v2-icon", freshGen))
        assertEquals("v2-icon", memory.get(key))
    }
}
