package com.example.sypayy.thumbnail

/**
 * Bounded snapshot history for non-destructive editor state.
 * A new edit after undo drops the obsolete redo branch.
 */
class ThumbnailHistory<T>(
    initial: T,
    private val capacity: Int = 50
) {
    private val snapshots = mutableListOf(initial)
    private var cursor = 0

    init {
        require(capacity >= 2) { "History capacity must be at least 2." }
    }

    val current: T
        get() = snapshots[cursor]

    val canUndo: Boolean
        get() = cursor > 0

    val canRedo: Boolean
        get() = cursor < snapshots.lastIndex

    fun push(snapshot: T): T {
        if (snapshot == current) return current
        while (snapshots.lastIndex > cursor) snapshots.removeAt(snapshots.lastIndex)
        snapshots.add(snapshot)
        if (snapshots.size > capacity) snapshots.removeAt(0)
        cursor = snapshots.lastIndex
        return current
    }

    fun undo(): T {
        if (canUndo) cursor--
        return current
    }

    fun redo(): T {
        if (canRedo) cursor++
        return current
    }

    fun reset(snapshot: T) {
        snapshots.clear()
        snapshots.add(snapshot)
        cursor = 0
    }
}
