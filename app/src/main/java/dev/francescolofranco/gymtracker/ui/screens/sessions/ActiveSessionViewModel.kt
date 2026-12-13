package dev.francescolofranco.gymtracker.ui.screens.sessions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.francescolofranco.gymtracker.data.db.entities.SessionEntity
import dev.francescolofranco.gymtracker.data.db.projections.SessionExerciseDetail
import dev.francescolofranco.gymtracker.data.prefs.UserPrefs
import dev.francescolofranco.gymtracker.data.repository.SessionRepository
import dev.francescolofranco.gymtracker.domain.WeightUnit
import dev.francescolofranco.gymtracker.domain.ExerciseSide
import dev.francescolofranco.gymtracker.service.TimerController
import dev.francescolofranco.gymtracker.ui.components.Loadable
import dev.francescolofranco.gymtracker.ui.components.RetryableViewModel
import dev.francescolofranco.gymtracker.ui.nav.SessionRoutes
import dev.francescolofranco.gymtracker.ui.screens.exercises.aggregateSessions
import dev.francescolofranco.gymtracker.ui.screens.exercises.detectPersonalRecords
import dev.francescolofranco.gymtracker.ui.screens.exercises.PersonalRecordType
import dev.francescolofranco.gymtracker.work.IdleSessionScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SetHints(
    val byExerciseId: Map<Long, List<HintRow>> = emptyMap(),
)

data class HintRow(
    val setNumber: Int,
    val side: ExerciseSide,
    val reps: Int?,
    val kg: Double?,
)

data class ActiveSessionContent(
    val session: SessionEntity?,
    val details: List<SessionExerciseDetail>,
    val unit: WeightUnit,
    val keepScreenOn: Boolean,
    val bodyWeightKg: Double? = null,
)

@HiltViewModel
class ActiveSessionViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: SessionRepository,
    private val idleScheduler: IdleSessionScheduler,
    private val timer: TimerController,
    private val userPrefs: UserPrefs,
) : RetryableViewModel() {

    private val sessionId: Long = checkNotNull(savedState.get<Long>(SessionRoutes.ACTIVE_ARG))

    val content: StateFlow<Loadable<ActiveSessionContent>> = combine(
        repo.observeSession(sessionId),
        repo.observeExerciseDetails(sessionId),
        userPrefs.unit,
        userPrefs.keepScreenOnDuringSession,
        userPrefs.bodyWeightKg,
    ) { session, details, unit, keepScreenOn, bodyWeightKg ->
        ActiveSessionContent(session, details, unit, keepScreenOn, bodyWeightKg)
    }.asLoadableState(viewModelScope)

    /*
     * Derive supporting state from the already-shared content flow. Previously these properties
     * opened Room/DataStore observers in addition to [content], so every set update could execute
     * the same relation query twice while the session was rendering.
     */
    val details: StateFlow<List<SessionExerciseDetail>> = content
        .map { (it as? Loadable.Ready)?.value?.details.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Anchor hints to the LAST COMPLETED session preceding this one (not the global latest,
     * which was the source of the "% always resets to 0" bug — once we logged a set in the
     * active session, the previous-session lookup picked us as our own anchor).
     *
     * The lightweight session-table observer makes the flow re-emit when a session is added,
     * completed, or deleted, without re-running this lookup on every set edit.
     */
    private val hintRequest = content
        .map { loadable ->
            val ready = (loadable as? Loadable.Ready)?.value
            ready?.session?.startedAt to ready?.details.orEmpty()
                .sortedBy { it.exercise.id }
                .map { detail ->
                    detail.exercise.id to detail.setLogs
                        .map { it.setNumber to it.side }
                        .distinct()
                        .sortedWith(compareBy({ it.first }, { it.second.ordinal }))
                }
        }
        .distinctUntilChanged()

    val hints: StateFlow<SetHints> = combine(
        hintRequest,
        repo.observeAllSessions(),
    ) { (anchor, exercises), _ ->
        anchor ?: return@combine SetHints()
        val byId = HashMap<Long, List<HintRow>>()
        exercises.forEach { (exerciseId, sets) ->
            byId[exerciseId] = sets.mapNotNull { (setNumber, side) ->
                repo.lastLoggedSetBefore(exerciseId, setNumber, side, anchor)?.let {
                    HintRow(setNumber, side, it.reps, it.kg)
                }
            }
        }
        SetHints(byId)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetHints())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val personalRecords: StateFlow<Map<Long, Set<PersonalRecordType>>> = combine(
        details
            .map { items ->
                items
                    .distinctBy { it.exercise.id }
                    .map { Triple(it.exercise.id, it.exercise.isBodyweight, it.exercise.isNegativeWeight) }
            }
            .distinctUntilChanged(),
        userPrefs.bodyWeightKg,
    ) { exercises, bodyWeightKg -> exercises to bodyWeightKg }
        .flatMapLatest { (exercises, bodyWeightKg) ->
            if (exercises.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(exercises.map { meta ->
                    repo.observeExerciseSetHistory(meta.first).map { rows ->
                        meta to rows
                    }
                }) { histories ->
                    histories.associate { (meta, rows) ->
                        val (exerciseId, isBodyweight, isNegativeWeight) = meta
                        val points = aggregateSessions(
                            rows,
                            isNegativeWeight = isNegativeWeight,
                            fallbackBodyWeightKg = bodyWeightKg,
                        )
                        exerciseId to detectPersonalRecords(points, isBodyweight)
                            .getOrElse(sessionId) { emptySet() }
                    }
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    // A buffered channel keeps a completed-end event across a brief collector gap (for example,
    // activity recreation) while still delivering it only once.
    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val exerciseSelectionMutex = Mutex()

    fun addExercise(exerciseId: Long) = viewModelScope.launch {
        exerciseSelectionMutex.withLock {
            repo.addExerciseToSession(sessionId, exerciseId)
        }
    }

    fun removeExercise(exerciseId: Long) = viewModelScope.launch {
        // Serialize with additions so a quick second tap can remove a newly inserted row.
        exerciseSelectionMutex.withLock {
            repo.observeExerciseDetails(sessionId).first()
                .filter { it.exercise.id == exerciseId }
                .forEach { repo.removeSessionExercise(it.sessionExercise.id) }
        }
    }

    fun removeSessionExercise(sessionExerciseId: Long) = viewModelScope.launch {
        repo.removeSessionExercise(sessionExerciseId)
    }

    fun reorderExercises(ids: List<Long>) = viewModelScope.launch {
        repo.reorderSessionExercises(ids)
    }

    fun createSuperset(leadId: Long, partnerId: Long) = viewModelScope.launch {
        if (repo.createSuperset(sessionId, leadId, partnerId)) {
            _events.send(Event.SupersetCreated(leadId, partnerId))
        } else {
            _events.send(Event.SupersetUnavailable)
        }
    }

    fun removeSuperset(leadId: Long, partnerId: Long) = viewModelScope.launch {
        repo.removeSuperset(sessionId, leadId, partnerId)
    }

    fun setExerciseSkipped(sessionExerciseId: Long, skipped: Boolean) = viewModelScope.launch {
        repo.setSessionExerciseSkipped(sessionExerciseId, skipped)
    }

    fun setExerciseNote(
        sessionExerciseId: Long,
        notes: String?,
        pinnedNotes: String?,
    ) = viewModelScope.launch {
        repo.updateSessionExerciseNote(sessionExerciseId, notes, pinnedNotes)
    }

    fun setSessionNotes(notes: String?) = viewModelScope.launch {
        repo.updateSessionNotes(sessionId, notes?.ifBlank { null })
    }

    fun logSet(setLogId: Long, reps: Int, kg: Double) = viewModelScope.launch {
        val bw = userPrefs.bodyWeightKg.first()
        repo.logSet(setLogId, reps = reps, kg = kg, bodyWeightKg = bw)
        // First ✓ implies the user has actually started; auto-promote a draft so it stops
        // being hidden from the home screen.
        repo.acceptSession(sessionId)
        idleScheduler.schedule(sessionId)
        timer.reset()
    }

    /** Explicit "Start workout" button — promotes a draft session to a real in-progress one. */
    fun acceptSession() = viewModelScope.launch {
        repo.acceptSession(sessionId)
    }

    fun unlogSet(setLogId: Long) = viewModelScope.launch {
        repo.unlogSet(setLogId)
    }

    /**
     * Persist a value the user typed into the numpad / bumped on the stepper but didn't
     * ✓-commit. Two behaviours roll up into the same call:
     *  1. The row's reps+kg are always written so the in-progress value survives navigation
     *     and LazyColumn recycling.
     *  2. If [kgFromExplicitEntry] is true (user actually typed kg in the numpad) AND this is
     *     the FIRST kg in this exercise, propagate it to all the other pending sets — the
     *     auto-fill the user asked for. A stepper rep bump passes false here so the hint kg
     *     doesn't propagate just because the user touched the row.
     */
    fun saveSetDraft(
        sessionExerciseId: Long,
        setLogId: Long,
        reps: Int?,
        kg: Double?,
        kgFromExplicitEntry: Boolean,
    ) = viewModelScope.launch {
        // "First explicit kg" = the user typed kg in the numpad AND no OTHER set has kg yet.
        // We exclude the source row from the check because the row may already have a draft
        // kg from a prior stepper-only interaction (which wrote the hint kg as a default) —
        // that shouldn't burn the auto-fill trigger before the user has actually entered a
        // real weight.
        val isFirstKg = kgFromExplicitEntry &&
            kg != null && kg != 0.0 &&
            !repo.anyOtherSetHasKg(sessionExerciseId, excludeSetLogId = setLogId)
        // Save this row's reps+kg draft first so reps don't get blown away by the bulk apply.
        repo.saveSetDraft(setLogId, reps, kg)
        if (isFirstKg) {
            repo.applyKgToPendingSets(sessionExerciseId, kg = kg)
        }
    }

    fun toggleSetSkipped(setLogId: Long, currentlySkipped: Boolean) = viewModelScope.launch {
        repo.setSetSkipped(setLogId, !currentlySkipped)
    }

    fun endSession() = viewModelScope.launch {
        val wasAccepted = repo.endSession(sessionId, java.time.Instant.now())
        idleScheduler.cancel(sessionId)
        // Tear the timer notification down — no session means nothing to display.
        timer.stop()
        // Drafts keep the previous quiet exit behaviour. Real workouts get a dedicated
        // completion destination that can be shared and revisited safely after rotation.
        _events.send(if (wasAccepted) Event.OpenCompleted(sessionId) else Event.Exit)
    }

    fun discardSession() = viewModelScope.launch {
        repo.deleteSession(sessionId)
        idleScheduler.cancel(sessionId)
        timer.stop()
        _events.send(Event.Exit)
    }

    sealed interface Event {
        data class SupersetCreated(val leadId: Long, val partnerId: Long) : Event
        data object SupersetUnavailable : Event
        data object Exit : Event
        data class OpenCompleted(val sessionId: Long) : Event
    }
}
