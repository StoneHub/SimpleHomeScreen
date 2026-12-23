package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.AppId

/**
 * Hides an app from the home screen, or shows it again. Hiding drops any dashboard pin for that app,
 * so it leaves the home screen immediately, while the app stays in the All Apps drawer and its
 * category page either way.
 *
 * The hide flag and the dashboard pin live in two different stores (preferences and the workspace
 * file), so there is no single transaction. The pin is removed first and the hide is only committed
 * once that save succeeds; a failed pin removal aborts the whole toggle so the two never drift
 * apart. The pin removal is injected as a function so this decision can be replayed against a fake
 * store, including one forced to fail, in unit tests.
 */
internal class HiddenAppCoordinator(
    private val isHidden: (String) -> Boolean,
    private val setHidden: (StoredAppId, Boolean) -> Unit,
    private val findPin: (StoredAppId) -> DashboardItem?,
    private val removePin: (String) -> Boolean,
) {
    /** The result of a toggle, so callers can tell a clean toggle from an aborted one. */
    internal enum class Result { TOGGLED, PIN_REMOVAL_FAILED }

    /**
     * Hides [appId] if it is shown, or shows it again if it is hidden. The hidden key is derived by
     * the caller's own keying, passed in so this class stays independent of the storage encoding.
     */
    fun toggle(appId: AppId, hiddenKey: String): Result {
        val storedId = appId.toStoredAppId()
        val hide = !isHidden(hiddenKey)
        if (hide) {
            val pin = findPin(storedId)
            if (pin != null && !removePin(pin.id)) return Result.PIN_REMOVAL_FAILED
        }
        setHidden(storedId, hide)
        return Result.TOGGLED
    }
}