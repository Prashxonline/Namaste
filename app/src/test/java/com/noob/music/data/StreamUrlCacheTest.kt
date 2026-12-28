package com.noob.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlCacheTest {

    @Test
    fun returnsCachedValueBeforeExpiryAndDropsAfterExpiry() {
        var now = 1_000L
        val cache = StreamUrlCache(maxEntries = 4, currentTimeMillis = { now })

        assertTrue(cache.put("vid/High", "https://example.com/a", expiresInSeconds = 10))
        assertEquals("https://example.com/a", cache["vid/High"]?.url)

        now += 10_000L
        assertNull(cache["vid/High"])
    }

    @Test
    fun staleGenerationCannotOverwriteInvalidatedEntry() {
        val cache = StreamUrlCache(maxEntries = 4, currentTimeMillis = { 0L })
        val staleGen = cache.generation("vid/High")

        cache.invalidatePrefix("vid/")
        assertFalse(cache.put("vid/High", "https://example.com/stale", expiresInSeconds = 60, expectedGeneration = staleGen))
        assertNull(cache["vid/High"])

        val freshGen = cache.generation("vid/High")
        assertTrue(cache.put("vid/High", "https://example.com/fresh", expiresInSeconds = 60, expectedGeneration = freshGen))
        assertNotNull(cache["vid/High"])
        assertEquals("https://example.com/fresh", cache["vid/High"]?.url)
    }

    @Test
    fun evictsLeastRecentlyUsedWhenOverCapacity() {
        val cache = StreamUrlCache(maxEntries = 2, currentTimeMillis = { 0L })
        cache.put("a", "url-a", 60)
        cache.put("b", "url-b", 60)
        // Touch "a" so "b" becomes least recently used.
        assertEquals("url-a", cache["a"]?.url)
        cache.put("c", "url-c", 60)

        assertNotNull(cache["a"])
        assertNull(cache["b"])
        assertNotNull(cache["c"])
    }
}
