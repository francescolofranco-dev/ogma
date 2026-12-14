package dev.francescolofranco.gymtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingPolicyTest {

    @Test
    fun showsWizardWhenNotCompletedYet() {
        assertTrue(shouldShowOnboardingWizard(hasCompletedOnboarding = false))
    }

    @Test
    fun hidesWizardWhenAlreadyCompleted() {
        assertFalse(shouldShowOnboardingWizard(hasCompletedOnboarding = true))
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
