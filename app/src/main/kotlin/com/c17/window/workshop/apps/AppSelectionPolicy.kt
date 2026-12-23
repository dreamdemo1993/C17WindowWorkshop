package com.c17.window.workshop.apps

internal object AppSelectionPolicy {
    fun <T> radialItems(
        availablePins: List<T>,
        identity: (T) -> Any,
        limit: Int,
    ): List<T> = availablePins.distinctBy(identity).take(limit)
}
