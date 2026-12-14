package dev.francescolofranco.gymtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingPolicyTest {

    @Test
    fun freshInstallShowsWizardAndDoesNotSilentlyComplete() {
        val decision = evaluateOnboarding(
            hasCompletedOnboarding = false,
            isDatabaseEmpty = true,
        )
        assertTrue(decision.shouldShowWizard)
        assertFalse(decision.shouldMarkCompletedSilently)
    }

    @Test
    fun existingUserUpgradingHidesWizardAndMarksCompletedSilently() {
        val decision = evaluateOnboarding(
            hasCompletedOnboarding = false,
            isDatabaseEmpty = false,
        )
        assertFalse(decision.shouldShowWizard)
        assertTrue(decision.shouldMarkCompletedSilently)
    }

    @Test
    fun completedUserWithEmptyDatabaseDoesNotShowWizard() {
        val decision = evaluateOnboarding(
            hasCompletedOnboarding = true,
            isDatabaseEmpty = true,
        )
        assertFalse(decision.shouldShowWizard)
        assertFalse(decision.shouldMarkCompletedSilently)
    }

    @Test
    fun completedUserWithExistingDataDoesNotShowWizard() {
        val decision = evaluateOnboarding(
            hasCompletedOnboarding = true,
            isDatabaseEmpty = false,
        )
        assertFalse(decision.shouldShowWizard)
        assertFalse(decision.shouldMarkCompletedSilently)
    }

    @Test
    fun stepsAreOrderedFromWelcomeToFirstWorkout() {
        assertEquals(
            listOf(
                OnboardingStep.WELCOME,
                OnboardingStep.SETUP,
                OnboardingStep.LOGGING,
                OnboardingStep.FIRST_WORKOUT,
            ),
            OnboardingStep.entries,
        )
    }
}
