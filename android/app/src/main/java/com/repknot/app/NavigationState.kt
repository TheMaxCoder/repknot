package com.repknot.app

/** Home is the root; every other page pushes on one back stack (task 109). */
data class NavigationState(val stack: List<String> = emptyList()) {
    /** The page on top; null is Home, or the logger over it. */
    val route: String? get() = stack.lastOrNull()
    fun push(route: String) = NavigationState(stack + route)
    /** Null leaves system Back unhandled. */
    fun back(): NavigationState? = if (stack.isEmpty()) null else NavigationState(stack.dropLast(1))
}

/**
 * Whether the workout logger fills the screen. A newly loaded current workout takes focus, except
 * right after a reminder tap: the reminder's destination wins even when the workout finishes
 * loading later (cold start; weekly review 2026-11-18, task 040).
 */
data class LoggerFocus(val focused: Boolean = true, val previousId: String? = null, val holdForReminder: Boolean = false) {
    fun sessionLoaded(sessionId: String?, loading: Boolean): LoggerFocus = when {
        sessionId != null && sessionId != previousId ->
            if (holdForReminder) copy(previousId = sessionId, holdForReminder = false)
            else copy(focused = true, previousId = sessionId)
        sessionId == null && !loading -> copy(previousId = null, holdForReminder = false)
        else -> this
    }
    /** The reminder opens Home for the check-in; a workout still loading must not take the screen back. */
    fun reminderOpened(loading: Boolean): LoggerFocus = copy(focused = false, holdForReminder = loading)
}
