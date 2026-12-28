/*
 * Adapted from vivizzz007/vivi-music (GPL-3.0) for NoobMusic.
 * Provides a bounded LRU stream-URL cache with per-entry expiry and generation tracking
 * so a slow, stale resolve can never overwrite a freshly invalidated entry.
 */
package com.noob.music.data

internal data class CachedStreamUrl(
    val url: String,
    val requestHeaders: Map<String, String> = emptyMap(),
)

internal class StreamUrlCache(
    private val maxEntries: Int = 500,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(
        val stream: CachedStreamUrl,
        val expiresAtMillis: Long,
    )

    private val entries = object : LinkedHashMap<String, Entry>(0, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>): Boolean =
            size > maxEntries
    }
    private val generations = HashMap<String, Long>()

    init {
        require(maxEntries > 0) { "maxEntries must be greater than zero" }
    }

    operator fun get(key: String): CachedStreamUrl? = synchronized(entries) {
        val entry = entries[key] ?: return@synchronized null
        if (entry.expiresAtMillis <= currentTimeMillis()) {
            entries.remove(key)
            advanceGeneration(key)
            null
        } else {
            entry.stream
        }
    }

    fun generation(key: String): Long = synchronized(entries) {
        generations[key] ?: 0L
    }

    fun put(
        key: String,
        url: String,
        expiresInSeconds: Int,
        requestHeaders: Map<String, String> = emptyMap(),
        expectedGeneration: Long = generation(key),
    ): Boolean {
        val now = currentTimeMillis()
        val ttlMillis = expiresInSeconds.coerceAtLeast(0).toLong() * 1_000L
        val expiresAtMillis = runCatching { Math.addExact(now, ttlMillis) }
            .getOrDefault(Long.MAX_VALUE)
        synchronized(entries) {
            if ((generations[key] ?: 0L) != expectedGeneration) return false
            entries[key] = Entry(
                stream = CachedStreamUrl(url, requestHeaders.toMap()),
                expiresAtMillis = expiresAtMillis,
            )
            return true
        }
    }

    fun invalidate(key: String) {
        synchronized(entries) {
            entries.remove(key)
            advanceGeneration(key)
        }
    }

    fun invalidatePrefix(prefix: String) {
        synchronized(entries) {
            val matched = entries.keys.filter { it.startsWith(prefix) }
            matched.forEach {
                entries.remove(it)
                advanceGeneration(it)
            }
            // Also bump any in-flight generation keys with this prefix even if not yet cached.
            generations.keys.filter { it.startsWith(prefix) }.forEach { advanceGeneration(it) }
        }
    }

    private fun advanceGeneration(key: String) {
        generations[key] = (generations[key] ?: 0L) + 1L
    }
}
