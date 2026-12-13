package dev.francescolofranco.gymtracker.ui.screens.sessions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.francescolofranco.gymtracker.data.db.entities.SessionEntity
import dev.francescolofranco.gymtracker.data.db.projections.SessionExerciseDetail
import dev.francescolofranco.gymtracker.data.prefs.UserPrefs
import dev.francescolofranco.gymtracker.data.repository.SessionRepository
import dev.francescolofranco.gymtracker.domain.ReviewPromptPolicy
import dev.francescolofranco.gymtracker.domain.WeightUnit
import dev.francescolofranco.gymtracker.ui.components.Loadable
import dev.francescolofranco.gymtracker.ui.components.RetryableViewModel
import dev.francescolofranco.gymtracker.ui.nav.SessionRoutes
import dev.francescolofranco.gymtracker.ui.review.ReviewPromptRecorder
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import javax.inject.Inject

data class SessionCompletedContent(
    val session: SessionEntity?,
    val details: List<SessionExerciseDetail>,
    val unit: WeightUnit,
    val completedWorkouts: Int,
    val showReviewPrompt: Boolean,
)

@HiltViewModel
class SessionCompletedViewModel @Inject constructor(
    savedState: SavedStateHandle,
    repo: SessionRepository,
    userPrefs: UserPrefs,
    private val reviewPromptRecorder: ReviewPromptRecorder,
) : RetryableViewModel() {

    private val sessionId: Long = checkNotNull(savedState.get<Long>(SessionRoutes.COMPLETE_ARG))
    private val evaluatedAt: Instant = Instant.now()
    private var promptHandled = false

    val content: StateFlow<Loadable<SessionCompletedContent>> = combine(
        repo.observeSession(sessionId),
        repo.observeExerciseDetails(sessionId),
        userPrefs.unit,
        repo.observeCompletedSessionCount(),
        userPrefs.reviewPromptState,
    ) { session, details, unit, completedWorkouts, reviewState ->
        val summary = summarizeFinishedSession(details)
        val showReviewPrompt = session != null && ReviewPromptPolicy.shouldShowPrompt(
            state = reviewState,
            completedWorkouts = completedWorkouts,
            sessionLoggedSetCount = summary.setCount,
            now = evaluatedAt,
        )
        SessionCompletedContent(
            session = session,
            details = details,
            unit = unit,
            completedWorkouts = completedWorkouts,
            showReviewPrompt = showReviewPrompt,
        )
    }.asLoadableState(viewModelScope)

    fun markStoreReviewOpened() {
        promptHandled = true
        reviewPromptRecorder.markStoreReviewOpened()
    }

    fun snoozeReviewPrompt() {
        if (promptHandled) return
        val completedWorkouts = (content.value as? Loadable.Ready)?.value?.completedWorkouts ?: return
        promptHandled = true
        reviewPromptRecorder.recordDismissed(completedWorkouts = completedWorkouts)
    }

    fun optOutReviewPrompt() {
        promptHandled = true
        reviewPromptRecorder.optOut()
    }

    /** Leaving the screen while a prompt is shown applies the same cooldown as tapping Not now. */
    fun deferVisiblePromptOnExit() {
        val current = (content.value as? Loadable.Ready)?.value ?: return
        if (!current.showReviewPrompt || promptHandled) return
        promptHandled = true
        reviewPromptRecorder.recordDismissed(completedWorkouts = current.completedWorkouts)
    }
}
