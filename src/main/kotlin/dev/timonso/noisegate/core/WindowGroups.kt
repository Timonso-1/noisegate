package dev.timonso.noisegate.core

/** Windows with exactly the same place share it: one box with a tab for each of them. */
object WindowGroups {

    /** The groups in the order of their first window, each with its windows in their order. */
    fun <T> of(windows: List<T>, placement: (T) -> WindowPlacement): List<List<T>> =
        windows.groupBy(placement).values.toList()

    /** The window of a group that is shown: the chosen one, otherwise the first. */
    fun <T> front(group: List<T>, chosen: Set<String>, name: (T) -> String): T =
        group.firstOrNull { name(it) in chosen } ?: group.first()

    /** The widths of the tabs in [space]. If they do not fit, all get the same share. */
    fun tabWidths(wanted: List<Int>, space: Int): List<Int> =
        if (wanted.sum() <= space) wanted else List(wanted.size) { (space / wanted.size).coerceAtLeast(1) }
}
