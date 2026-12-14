package dev.francescolofranco.gymtracker.domain

enum class OnboardingStep {
    WELCOME,
    SETUP,
    LOGGING,
    FIRST_WORKOUT,
}

fun shouldShowOnboardingWizard(hasCompletedOnboarding: Boolean): Boolean = !hasCompletedOnboarding
