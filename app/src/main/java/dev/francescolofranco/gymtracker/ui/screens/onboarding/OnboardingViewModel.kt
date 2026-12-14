package dev.francescolofranco.gymtracker.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.francescolofranco.gymtracker.data.db.dao.ExerciseDao
import dev.francescolofranco.gymtracker.data.db.dao.SessionDao
import dev.francescolofranco.gymtracker.data.db.dao.TemplateDao
import dev.francescolofranco.gymtracker.data.prefs.UserPrefs
import dev.francescolofranco.gymtracker.data.repository.SessionRepository
import dev.francescolofranco.gymtracker.domain.WeightUnit
import dev.francescolofranco.gymtracker.domain.evaluateOnboarding
import dev.francescolofranco.gymtracker.service.TimerController
import dev.francescolofranco.gymtracker.work.IdleSessionScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface OnboardingHostState {
    data object Loading : OnboardingHostState
    data class Ready(
        val visible: Boolean,
        val isReplay: Boolean,
        val unit: WeightUnit,
        val weeklyGoal: Int,
    ) : OnboardingHostState
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userPrefs: UserPrefs,
    private val exerciseDao: ExerciseDao,
    private val sessionDao: SessionDao,
    private val templateDao: TemplateDao,
    private val sessionRepo: SessionRepository,
    private val idleScheduler: IdleSessionScheduler,
    private val timer: TimerController,
) : ViewModel() {

    private data class VisibilityFlags(
        val visible: Boolean,
        val isReplay: Boolean,
    )

    private val visibilityFlags = MutableStateFlow<VisibilityFlags?>(null)

    val state: StateFlow<OnboardingHostState> = combine(
        visibilityFlags,
        userPrefs.unit,
        userPrefs.weeklyGoal,
    ) { flags, unit, weeklyGoal ->
        if (flags == null) {
            OnboardingHostState.Loading
        } else {
            OnboardingHostState.Ready(
                visible = flags.visible,
                isReplay = flags.isReplay,
                unit = unit,
                weeklyGoal = weeklyGoal,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OnboardingHostState.Loading,
    )

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val completed = userPrefs.hasCompletedOnboarding.first()
            val isDbEmpty = if (completed) {
                false
            } else {
                withContext(Dispatchers.IO) {
                    exerciseDao.all().isEmpty() &&
                        sessionDao.allSessions().isEmpty() &&
                        templateDao.all().isEmpty()
                }
            }
            val decision = evaluateOnboarding(
                hasCompletedOnboarding = completed,
                isDatabaseEmpty = isDbEmpty,
            )
            if (decision.shouldMarkCompletedSilently) {
                userPrefs.setHasCompletedOnboarding(true)
            }
            visibilityFlags.value = VisibilityFlags(
                visible = decision.shouldShowWizard,
                isReplay = false,
            )
        }
    }

    fun openFromSettings() {
        visibilityFlags.value = VisibilityFlags(visible = true, isReplay = true)
    }

    fun setUnit(unit: WeightUnit) = viewModelScope.launch {
        userPrefs.setUnit(unit)
    }

    fun setWeeklyGoal(goal: Int) = viewModelScope.launch {
        userPrefs.setWeeklyGoal(goal)
    }

    fun dismiss() = viewModelScope.launch {
        val current = visibilityFlags.value
        if (current != null && !current.isReplay) {
            userPrefs.setHasCompletedOnboarding(true)
        }
        visibilityFlags.value = VisibilityFlags(visible = false, isReplay = false)
    }

    fun completeAndStartFirstWorkout() = viewModelScope.launch {
        userPrefs.setHasCompletedOnboarding(true)
        val existing = sessionRepo.activeSession()
        val id = existing?.id ?: sessionRepo.startSession(templateId = null)
        idleScheduler.schedule(id)
        if (existing == null) timer.stop()
        visibilityFlags.value = VisibilityFlags(visible = false, isReplay = false)
        _events.send(Event.OpenActiveSession(id))
    }

    fun completeAndOpenTemplates() = viewModelScope.launch {
        userPrefs.setHasCompletedOnboarding(true)
        visibilityFlags.value = VisibilityFlags(visible = false, isReplay = false)
        _events.send(Event.OpenTemplates)
    }

    sealed interface Event {
        data class OpenActiveSession(val sessionId: Long) : Event
        data object OpenTemplates : Event
    }
}
