package dev.francescolofranco.gymtracker.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.francescolofranco.gymtracker.domain.ReviewPromptState
import dev.francescolofranco.gymtracker.domain.WeekMode
import dev.francescolofranco.gymtracker.domain.WeightUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

open class UserPrefs(private val context: Context? = null) {

    private object Keys {
        val WEEKLY_GOAL = intPreferencesKey("weekly_session_goal")
        val UNIT = stringPreferencesKey("unit")
        val BODY_WEIGHT_KG = doublePreferencesKey("body_weight_kg")
        val WEEK_MODE = stringPreferencesKey("week_mode")
        val DRIVE_BACKUP_ENABLED = booleanPreferencesKey("drive_backup_enabled")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val HAS_OFFERED_DRIVE_RESTORE = booleanPreferencesKey("has_offered_drive_restore")
        val TIMER_OVERLAY_ENABLED = booleanPreferencesKey("timer_overlay_enabled")
        val KEEP_SCREEN_ON_DURING_SESSION = booleanPreferencesKey("keep_screen_on_during_session")
        val LAST_BACKUP_HASH = stringPreferencesKey("last_backup_hash")
        val REVIEW_STORE_OPENED = booleanPreferencesKey("review_store_opened")
        val REVIEW_PROMPT_OPTED_OUT = booleanPreferencesKey("review_prompt_opted_out")
        val REVIEW_PROMPT_DISMISS_COUNT = intPreferencesKey("review_prompt_dismiss_count")
        val REVIEW_PROMPT_LAST_DISMISSED_AT = longPreferencesKey("review_prompt_last_dismissed_at")
        val REVIEW_PROMPT_COMPLETED_WORKOUTS_AT_DISMISS =
            intPreferencesKey("review_prompt_completed_workouts_at_dismiss")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    }

    private val dataStore: DataStore<Preferences>? by lazy {
        context?.dataStore
    }

    val weeklyGoal: Flow<Int> = dataStore?.data?.map { (it[Keys.WEEKLY_GOAL] ?: 4).coerceIn(1, 7) } ?: flowOf(4)

    suspend fun setWeeklyGoal(goal: Int) {
        dataStore?.edit { it[Keys.WEEKLY_GOAL] = goal.coerceIn(1, 7) }
    }

    val unit: Flow<WeightUnit> = dataStore?.data?.map { p ->
        runCatching { WeightUnit.valueOf(p[Keys.UNIT] ?: WeightUnit.KG.name) }.getOrDefault(WeightUnit.KG)
    } ?: flowOf(WeightUnit.KG)

    open val bodyWeightKg: Flow<Double?> = dataStore?.data?.map { p ->
        p[Keys.BODY_WEIGHT_KG]?.takeIf { it.isFinite() && it > 0.0 }
    } ?: flowOf(null)

    val weekMode: Flow<WeekMode> = dataStore?.data?.map { p ->
        runCatching { WeekMode.valueOf(p[Keys.WEEK_MODE] ?: WeekMode.ROLLING_7.name) }.getOrDefault(WeekMode.ROLLING_7)
    } ?: flowOf(WeekMode.ROLLING_7)

    val driveBackupEnabled: Flow<Boolean> = dataStore?.data?.map { p ->
        p[Keys.DRIVE_BACKUP_ENABLED] ?: false
    } ?: flowOf(false)

    open val lastBackupAt: Flow<Instant?> = dataStore?.data?.map { p ->
        p[Keys.LAST_BACKUP_AT]?.let(Instant::ofEpochMilli)
    } ?: flowOf(null)

    open val lastBackupHash: Flow<String?> = dataStore?.data?.map { p ->
        p[Keys.LAST_BACKUP_HASH]
    } ?: flowOf(null)

    val hasOfferedDriveRestore: Flow<Boolean> = dataStore?.data?.map { p ->
        p[Keys.HAS_OFFERED_DRIVE_RESTORE] ?: false
    } ?: flowOf(false)

    open val hasCompletedOnboarding: Flow<Boolean> = dataStore?.data?.map { p ->
        p[Keys.HAS_COMPLETED_ONBOARDING] ?: false
    } ?: flowOf(false)

    val keepScreenOnDuringSession: Flow<Boolean> = dataStore?.data?.map { p ->
        p[Keys.KEEP_SCREEN_ON_DURING_SESSION] ?: false
    } ?: flowOf(false)

    val timerOverlayEnabled: Flow<Boolean> = dataStore?.data?.map { p ->
        p[Keys.TIMER_OVERLAY_ENABLED] ?: true
    } ?: flowOf(true)

    open val reviewPromptState: Flow<ReviewPromptState> = dataStore?.data?.map { p ->
        ReviewPromptState(
            hasOpenedStoreReview = p[Keys.REVIEW_STORE_OPENED] ?: false,
            optedOut = p[Keys.REVIEW_PROMPT_OPTED_OUT] ?: false,
            dismissCount = (p[Keys.REVIEW_PROMPT_DISMISS_COUNT] ?: 0).coerceAtLeast(0),
            lastDismissedAt = p[Keys.REVIEW_PROMPT_LAST_DISMISSED_AT]?.let(Instant::ofEpochMilli),
            completedWorkoutsAtLastDismiss =
                (p[Keys.REVIEW_PROMPT_COMPLETED_WORKOUTS_AT_DISMISS] ?: 0).coerceAtLeast(0),
        )
    } ?: flowOf(ReviewPromptState())

    suspend fun setTimerOverlayEnabled(enabled: Boolean) {
        dataStore?.edit { it[Keys.TIMER_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setUnit(unit: WeightUnit) {
        dataStore?.edit { it[Keys.UNIT] = unit.name }
    }

    open suspend fun setBodyWeightKg(kg: Double?) {
        dataStore?.edit { prefs ->
            if (kg == null || !kg.isFinite() || kg <= 0.0) {
                prefs.remove(Keys.BODY_WEIGHT_KG)
            } else {
                prefs[Keys.BODY_WEIGHT_KG] = kg
            }
        }
    }

    suspend fun setWeekMode(mode: WeekMode) {
        dataStore?.edit { it[Keys.WEEK_MODE] = mode.name }
    }

    suspend fun setDriveBackupEnabled(enabled: Boolean) {
        dataStore?.edit { it[Keys.DRIVE_BACKUP_ENABLED] = enabled }
    }

    open suspend fun setLastBackupAt(at: Instant) {
        dataStore?.edit { it[Keys.LAST_BACKUP_AT] = at.toEpochMilli() }
    }

    open suspend fun setLastBackupHash(hash: String?) {
        dataStore?.edit {
            if (hash == null) {
                it.remove(Keys.LAST_BACKUP_HASH)
            } else {
                it[Keys.LAST_BACKUP_HASH] = hash
            }
        }
    }

    suspend fun setHasOfferedDriveRestore(offered: Boolean) {
        dataStore?.edit { it[Keys.HAS_OFFERED_DRIVE_RESTORE] = offered }
    }

    suspend fun setKeepScreenOnDuringSession(enabled: Boolean) {
        dataStore?.edit { it[Keys.KEEP_SCREEN_ON_DURING_SESSION] = enabled }
    }

    open suspend fun markStoreReviewOpened() {
        dataStore?.edit { it[Keys.REVIEW_STORE_OPENED] = true }
    }

    open suspend fun recordReviewPromptDismissed(at: Instant, completedWorkouts: Int) {
        dataStore?.edit { prefs ->
            val currentCount = (prefs[Keys.REVIEW_PROMPT_DISMISS_COUNT] ?: 0).coerceAtLeast(0)
            prefs[Keys.REVIEW_PROMPT_DISMISS_COUNT] = currentCount + 1
            prefs[Keys.REVIEW_PROMPT_LAST_DISMISSED_AT] = at.toEpochMilli()
            prefs[Keys.REVIEW_PROMPT_COMPLETED_WORKOUTS_AT_DISMISS] = completedWorkouts.coerceAtLeast(0)
        }
    }

    open suspend fun optOutReviewPrompt() {
        dataStore?.edit { it[Keys.REVIEW_PROMPT_OPTED_OUT] = true }
    }

    open suspend fun setHasCompletedOnboarding(completed: Boolean) {
        dataStore?.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }
}
