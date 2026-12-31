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
}
