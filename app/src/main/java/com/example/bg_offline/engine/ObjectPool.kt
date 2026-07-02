package com.example.bg_offline.engine

/**
 * Simple fixed-growth object pool to avoid per-frame allocations (bullets,
 * particles). Objects are created up front and recycled via [obtain].
 */
class ObjectPool<T>(initialSize: Int, private val factory: () -> T) {

    private val items = ArrayList<T>(initialSize)

    init {
        repeat(initialSize) { items.add(factory()) }
    }

    /** All managed objects; callers iterate and check each object's own active flag. */
    val all: List<T> get() = items

    /**
     * Returns an inactive object (per [isActive]); grows the pool if all are busy.
     */
    fun obtain(isActive: (T) -> Boolean): T {
        for (i in items.indices) {
            val it = items[i]
            if (!isActive(it)) return it
        }
        val created = factory()
        items.add(created)
        return created
    }
}
