package dev.francescolofranco.gymtracker.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ReviewPromptPolicyTest {

    private val baseNow = Instant.parse("2026-12-13T10:00:00Z")

    @Test
    fun hiddenUntilMinimumCompletedWorkoutsReached() {
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = ReviewPromptState(),
                completedWorkouts = ReviewPromptPolicy.MIN_COMPLETED_WORKOUTS - 1,
                sessionLoggedSetCount = 5,
                now = baseNow,
            ),
        )
        assertTrue(
            ReviewPromptPolicy.shouldShowPrompt(
                state = ReviewPromptState(),
                completedWorkouts = ReviewPromptPolicy.MIN_COMPLETED_WORKOUTS,
                sessionLoggedSetCount = 1,
                now = baseNow,
            ),
        )
    }

    @Test
    fun hiddenWhenSessionHasNoLoggedSets() {
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = ReviewPromptState(),
                completedWorkouts = 10,
                sessionLoggedSetCount = 0,
                now = baseNow,
            ),
        )
    }

    @Test
    fun hiddenWhenStoreReviewAlreadyOpenedOrOptedOut() {
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = ReviewPromptState(hasOpenedStoreReview = true),
                completedWorkouts = 10,
                sessionLoggedSetCount = 4,
                now = baseNow,
            ),
        )
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = ReviewPromptState(optedOut = true),
                completedWorkouts = 10,
                sessionLoggedSetCount = 4,
                now = baseNow,
            ),
        )
    }

    @Test
    fun hiddenWhenMaxDismissCountReached() {
        val state = ReviewPromptState(
            dismissCount = ReviewPromptPolicy.MAX_DISMISS_COUNT,
            lastDismissedAt = baseNow.minus(ReviewPromptPolicy.REPROMPT_COOLDOWN).minusSeconds(60),
            completedWorkoutsAtLastDismiss = 3,
        )
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = state,
                completedWorkouts = 20,
                sessionLoggedSetCount = 4,
                now = baseNow,
            ),
        )
    }

    @Test
    fun repromptsOnlyAfterBothCooldownAndAdditionalWorkouts() {
        val dismissedAt = baseNow
        val state = ReviewPromptState(
            dismissCount = 1,
            lastDismissedAt = dismissedAt,
            completedWorkoutsAtLastDismiss = 3,
        )
        val afterCooldown = dismissedAt.plus(ReviewPromptPolicy.REPROMPT_COOLDOWN)
        val requiredWorkouts = 3 + ReviewPromptPolicy.MIN_WORKOUTS_BETWEEN_PROMPTS

        // Before cooldown even with enough workouts
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = state,
                completedWorkouts = requiredWorkouts + 5,
                sessionLoggedSetCount = 4,
                now = afterCooldown.minusSeconds(1),
            ),
        )

        // After cooldown but not enough additional workouts
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = state,
                completedWorkouts = requiredWorkouts - 1,
                sessionLoggedSetCount = 4,
                now = afterCooldown,
            ),
        )

        // Clock moved before lastDismissedAt
        assertFalse(
            ReviewPromptPolicy.shouldShowPrompt(
                state = state,
                completedWorkouts = requiredWorkouts + 5,
                sessionLoggedSetCount = 4,
                now = dismissedAt.minusSeconds(60),
            ),
        )

        // Both cooldown and workout count satisfied
        assertTrue(
            ReviewPromptPolicy.shouldShowPrompt(
                state = state,
                completedWorkouts = requiredWorkouts,
                sessionLoggedSetCount = 4,
                now = afterCooldown,
            ),
        )
    }
}
