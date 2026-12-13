package dev.francescolofranco.gymtracker.domain

import java.time.Duration
import java.time.Instant

data class ReviewPromptState(
    val hasOpenedStoreReview: Boolean = false,
    val optedOut: Boolean = false,
    val dismissCount: Int = 0,
    val lastDismissedAt: Instant? = null,
    val completedWorkoutsAtLastDismiss: Int = 0,
)

object ReviewPromptPolicy {
    /** Require a few completed sessions before asking so the user has genuine experience with Ogma. */
    const val MIN_COMPLETED_WORKOUTS = 3

    /** Stop prompting automatically once the user has deferred or ignored it this many times. */
    const val MAX_DISMISS_COUNT = 3

    /** Additional completed workouts required before prompting again after a dismissal. */
    const val MIN_WORKOUTS_BETWEEN_PROMPTS = 5

    /** Elapsed time required before prompting again after a dismissal. */
    val REPROMPT_COOLDOWN: Duration = Duration.ofDays(30)

    fun shouldShowPrompt(
        state: ReviewPromptState,
        completedWorkouts: Int,
        sessionLoggedSetCount: Int,
        now: Instant,
    ): Boolean {
        if (state.hasOpenedStoreReview || state.optedOut) return false
        if (sessionLoggedSetCount <= 0) return false
        if (completedWorkouts < MIN_COMPLETED_WORKOUTS) return false
        if (state.dismissCount >= MAX_DISMISS_COUNT) return false

        val lastDismissedAt = state.lastDismissedAt
        if (lastDismissedAt != null) {
            if (now.isBefore(lastDismissedAt.plus(REPROMPT_COOLDOWN))) return false
            if (completedWorkouts < state.completedWorkoutsAtLastDismiss + MIN_WORKOUTS_BETWEEN_PROMPTS) {
                return false
            }
        }

        return true
    }
}
