package dev.francescolofranco.gymtracker.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.francescolofranco.gymtracker.data.prefs.UserPrefs
import dev.francescolofranco.gymtracker.domain.WeightUnit
import dev.francescolofranco.gymtracker.ui.components.Loadable
import dev.francescolofranco.gymtracker.ui.components.RetryableViewModel
import dev.francescolofranco.gymtracker.ui.review.ReviewPromptRecorder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsContent(
    val unit: WeightUnit,
    val keepScreenOnDuringSession: Boolean,
    val timerOverlayEnabled: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: UserPrefs,
    private val reviewPromptRecorder: ReviewPromptRecorder,
) : RetryableViewModel() {

    val content: StateFlow<Loadable<SettingsContent>> = combine(
        prefs.unit,
        prefs.keepScreenOnDuringSession,
        prefs.timerOverlayEnabled,
    ) { unit, keepScreenOn, timerOverlayEnabled ->
        SettingsContent(unit, keepScreenOn, timerOverlayEnabled)
    }.asLoadableState(viewModelScope)

    fun setUnit(u: WeightUnit) = viewModelScope.launch { prefs.setUnit(u) }

    fun setTimerOverlayEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setTimerOverlayEnabled(enabled)
    }

    fun setKeepScreenOnDuringSession(enabled: Boolean) = viewModelScope.launch {
        prefs.setKeepScreenOnDuringSession(enabled)
    }

    fun markStoreReviewOpened() {
        reviewPromptRecorder.markStoreReviewOpened()
    }
}
