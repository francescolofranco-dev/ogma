package dev.francescolofranco.gymtracker.ui.review

import dev.francescolofranco.gymtracker.data.prefs.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists review-prompt decisions on an application-scoped coroutine scope so writes triggered
 * while a screen is popping off the back stack (such as tapping Done on SessionCompletedScreen)
 * are never cancelled mid-flight.
 */
@Singleton
class ReviewPromptRecorder private constructor(
    private val prefs: UserPrefs,
    private val scope: CoroutineScope,
) {
    @Inject
    constructor(prefs: UserPrefs) : this(
        prefs = prefs,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    )

    fun markStoreReviewOpened() {
        scope.launch { prefs.markStoreReviewOpened() }
    }

    fun recordDismissed(completedWorkouts: Int, at: Instant = Instant.now()) {
        scope.launch { prefs.recordReviewPromptDismissed(at = at, completedWorkouts = completedWorkouts) }
    }

    fun optOut() {
        scope.launch { prefs.optOutReviewPrompt() }
    }

    internal companion object {
        fun forTest(prefs: UserPrefs, scope: CoroutineScope): ReviewPromptRecorder =
            ReviewPromptRecorder(prefs, scope)
    }
}
