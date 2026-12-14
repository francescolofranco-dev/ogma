package dev.francescolofranco.gymtracker.domain

enum class OnboardingStep {
    WELCOME,
    SETUP,
    LOGGING,
    FIRST_WORKOUT,
}

data class OnboardingDecision(
    val shouldShowWizard: Boolean,
    val shouldMarkCompletedSilently: Boolean,
)

fun evaluateOnboarding(
    hasCompletedOnboarding: Boolean,
    isDatabaseEmpty: Boolean,
): OnboardingDecision = when {
    hasCompletedOnboarding -> OnboardingDecision(
        shouldShowWizard = false,
        shouldMarkCompletedSilently = false,
    )
    !isDatabaseEmpty -> OnboardingDecision(
        shouldShowWizard = false,
        shouldMarkCompletedSilently = true,
    )
    else -> OnboardingDecision(
        shouldShowWizard = true,
        shouldMarkCompletedSilently = false,
    )
}
