package dev.francescolofranco.gymtracker.data.backup

import androidx.room.withTransaction
import dev.francescolofranco.gymtracker.data.db.AppDatabase
import dev.francescolofranco.gymtracker.data.db.entities.ExerciseEntity
import dev.francescolofranco.gymtracker.data.db.entities.SessionEntity
import dev.francescolofranco.gymtracker.data.db.entities.SessionExerciseEntity
import dev.francescolofranco.gymtracker.data.db.entities.SetLogEntity
import dev.francescolofranco.gymtracker.data.db.entities.TemplateEntity
import dev.francescolofranco.gymtracker.data.db.entities.TemplateExerciseEntity
import dev.francescolofranco.gymtracker.domain.Muscle
import dev.francescolofranco.gymtracker.domain.ExerciseSide
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

class BackupParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class BackupSummary(
    val exercises: Int,
    val templates: Int,
    val templateExercises: Int,
    val sessions: Int,
    val sessionExercises: Int,
    val setLogs: Int,
    val exportedAt: Instant?,
)

@Singleton
open class BackupImporter {
    private val db: AppDatabase?

    @Inject
    constructor(db: AppDatabase) {
        this.db = db
    }

    constructor() {
        this.db = null
    }

    /**
     * Replaces the entire local DB with the contents of [json]. Wraps the wipe + re-insert in a
     * single transaction so a failure mid-restore leaves the previous DB intact.
     */
    open fun inspectJson(json: String): BackupSummary = parseBackup(json).summary

    open suspend fun importFromJson(json: String): BackupSummary {
        val parsed = parseBackup(json)
        val exercises = parsed.exercises
        val templates = parsed.templates
        val templateExercises = parsed.templateExercises
        val sessions = parsed.sessions
        val sessionExercises = parsed.sessionExercises
        val setLogs = parsed.setLogs

        val database = checkNotNull(db)
        database.withTransaction {
            // Clear in FK-safe order (children first).
            database.setLogDao().deleteAll()
            database.sessionDao().deleteAllSessionExercises()
            database.sessionDao().deleteAllSessions()
            database.templateDao().deleteAllTemplateExercises()
            database.templateDao().deleteAllTemplates()
            database.exerciseDao().deleteAll()

            // Insert in parent-first order.
            database.exerciseDao().replaceAll(exercises)
            database.templateDao().replaceTemplates(templates)
            database.templateDao().replaceTemplateExercises(templateExercises)
            database.sessionDao().replaceSessions(sessions)
            database.sessionDao().replaceSessionExercises(sessionExercises)
            database.setLogDao().replaceAll(setLogs)
        }

        return parsed.summary
    }

    internal fun parseBackup(json: String): ParsedBackup {
        val root = parseRoot(json)
        val schemaVersion = root.optInt(BackupSchema.K_SCHEMA_VERSION, -1)
        if (schemaVersion < BackupSchema.MIN_SUPPORTED_VERSION || schemaVersion > BackupSchema.CURRENT_SCHEMA_VERSION) {
            throw BackupParseException(
                "Unsupported backup schema $schemaVersion " +
                    "(supported: ${BackupSchema.MIN_SUPPORTED_VERSION}..${BackupSchema.CURRENT_SCHEMA_VERSION}).",
            )
        }
        val exportedAt = root.optStringOrNull(BackupSchema.K_EXPORTED_AT)?.let { runCatching { Instant.parse(it) }.getOrNull() }

        val rawExercises = parseList(root, BackupSchema.K_EXERCISES) { it.parseExercise() }
        val exercises = if (schemaVersion < 8) {
            rawExercises.map { ex ->
                if (ex.name.lowercase(java.util.Locale.ROOT).contains("assisted")) {
                    ex.copy(isNegativeWeight = true, isBodyweight = false)
                } else {
                    ex
                }
            }
        } else {
            rawExercises
        }
        val templates = parseList(root, BackupSchema.K_TEMPLATES) { it.parseTemplate() }
        val templateExercises = parseList(root, BackupSchema.K_TEMPLATE_EXERCISES) { it.parseTemplateExercise() }
        val sessions = parseList(root, BackupSchema.K_SESSIONS) { it.parseSession() }
        val sessionExercises = parseList(root, BackupSchema.K_SESSION_EXERCISES) { it.parseSessionExercise() }
        val rawSetLogs = parseList(root, BackupSchema.K_SET_LOGS) { it.parseSetLog() }

        val assistedOffsetExerciseIds = if (schemaVersion < 8) {
            exercises
                .filter { it.name.lowercase(java.util.Locale.ROOT).contains("assisted") }
                .mapTo(HashSet()) { it.id }
        } else {
            emptySet()
        }
        val assistedOffsetSessionExerciseIds = sessionExercises
            .filter { it.exerciseId in assistedOffsetExerciseIds }
            .mapTo(HashSet()) { it.id }
        val negativeExerciseIds = exercises.filter { it.isNegativeWeight }.mapTo(HashSet()) { it.id }
        val negativeSessionExerciseIds = sessionExercises
            .filter { it.exerciseId in negativeExerciseIds }
            .mapTo(HashSet()) { it.id }
        val setLogs = if (negativeSessionExerciseIds.isEmpty() && assistedOffsetSessionExerciseIds.isEmpty()) {
            rawSetLogs
        } else {
            rawSetLogs.map { log ->
                val kg = log.kg
                when {
                    kg == null || kg == 0.0 -> log
                    log.sessionExerciseId in assistedOffsetSessionExerciseIds && kotlin.math.abs(kg) <= 70.0 ->
                        log.copy(kg = kotlin.math.abs(kg) - 70.0)
                    log.sessionExerciseId in negativeSessionExerciseIds ->
                        log.copy(kg = -kotlin.math.abs(kg))
                    else -> log
                }
            }
        }

        validateBackupData(exercises, templates, templateExercises, sessions, sessionExercises, setLogs)
        val summary = BackupSummary(
            exercises = exercises.size,
            templates = templates.size,
            templateExercises = templateExercises.size,
            sessions = sessions.size,
            sessionExercises = sessionExercises.size,
            setLogs = setLogs.size,
            exportedAt = exportedAt,
        )
        return ParsedBackup(
            exercises,
            templates,
            templateExercises,
            sessions,
            sessionExercises,
            setLogs,
            summary,
        )
    }

    private fun parseRoot(json: String): JSONObject = try {
        JSONObject(json)
    } catch (t: Throwable) {
        throw BackupParseException("Backup file is not valid JSON.", t)
    }

    private inline fun <T> parseList(
        root: JSONObject,
        key: String,
        crossinline parse: (JSONObject) -> T,
    ): List<T> {
        val arr = root.optJSONArray(key)
            ?: throw BackupParseException("Backup is missing the required '$key' collection.")
        return (0 until arr.length()).map { i ->
            try { parse(arr.getJSONObject(i)) } catch (t: Throwable) {
                throw BackupParseException("Failed to parse $key[$i]: ${t.message}", t)
            }
        }
    }

}

internal data class ParsedBackup(
    val exercises: List<ExerciseEntity>,
    val templates: List<TemplateEntity>,
    val templateExercises: List<TemplateExerciseEntity>,
    val sessions: List<SessionEntity>,
    val sessionExercises: List<SessionExerciseEntity>,
    val setLogs: List<SetLogEntity>,
    val summary: BackupSummary,
)

private fun JSONObject.parseExercise(): ExerciseEntity {
    // v2 stores `primaryMuscles` as an array; v1 used a single `primaryMuscle` string.
    // Accept either so backups from earlier releases still import cleanly.
    val primaries: Set<Muscle> = optJSONArray("primaryMuscles")
        ?.let { parseMuscleSet(it) }
        ?: setOf(Muscle.valueOf(getString("primaryMuscle")))
    val unilateral = optBoolean("isUnilateral", false)
    val negativeWeight = optBoolean("isNegativeWeight", false)
    return ExerciseEntity(
        id = getLong("id"),
        name = getString("name"),
        primaryMuscles = primaries,
        secondaryMuscles = parseMuscleSet(optJSONArray("secondaryMuscles")),
        targetSets = getInt("targetSets"),
        repRangeMin = getInt("repRangeMin"),
        repRangeMax = getInt("repRangeMax"),
        isBodyweight = getBoolean("isBodyweight") && !negativeWeight,
        isUnilateral = unilateral,
        isWeightPerSide = !unilateral && optBoolean("isWeightPerSide", false),
        isNegativeWeight = negativeWeight,
        createdAt = Instant.parse(getString("createdAt")),
        deletedAt = optStringOrNull("deletedAt")?.let { Instant.parse(it) },
    )
}

private fun JSONObject.parseTemplate(): TemplateEntity = TemplateEntity(
    id = getLong("id"),
    name = getString("name"),
    createdAt = Instant.parse(getString("createdAt")),
)

private fun JSONObject.parseTemplateExercise(): TemplateExerciseEntity = TemplateExerciseEntity(
    templateId = getLong("templateId"),
    exerciseId = getLong("exerciseId"),
    orderInTemplate = getInt("orderInTemplate"),
)

private fun JSONObject.parseSession(): SessionEntity {
    val startedAt = Instant.parse(getString("startedAt"))
    // Old backups (schema v1/v2) had no acceptedAt — treat those sessions as already
    // accepted at their start time so they keep showing in history after restore.
    val acceptedAt = if (has("acceptedAt") && !isNull("acceptedAt")) {
        optStringOrNull("acceptedAt")?.let { Instant.parse(it) }
    } else {
        startedAt
    }
    return SessionEntity(
        id = getLong("id"),
        startedAt = startedAt,
        endedAt = optStringOrNull("endedAt")?.let { Instant.parse(it) },
        notes = optStringOrNull("notes"),
        templateId = if (isNull("templateId")) null else optLong("templateId").takeIf { it != 0L },
        acceptedAt = acceptedAt,
    )
}

private fun JSONObject.parseSessionExercise(): SessionExerciseEntity {
    val notes = optStringOrNull("notes")
    val isPinned = notes != null && optBoolean("isNotePinned", false)
    // Backups from before the lifecycle field existed treat their notes as freshly written so
    // the latest one remains useful in the next exercise occurrence after a restore.
    val carryForward = notes != null && (
        isPinned ||
            if (has("noteCarryForward")) optBoolean("noteCarryForward", false) else true
        )
    return SessionExerciseEntity(
        id = getLong("id"),
        sessionId = getLong("sessionId"),
        exerciseId = getLong("exerciseId"),
        orderInSession = getInt("orderInSession"),
        notes = if (isPinned) null else notes,
        pinnedNotes = optStringOrNull("pinnedNotes") ?: notes.takeIf { isPinned },
        noteCarryForward = !isPinned && carryForward,
        isSkipped = getBoolean("isSkipped"),
        supersetLeadId = if (isNull("supersetLeadId")) null else getLong("supersetLeadId"),
    )
}

private fun JSONObject.parseSetLog(): SetLogEntity = SetLogEntity(
    id = getLong("id"),
    sessionExerciseId = getLong("sessionExerciseId"),
    setNumber = getInt("setNumber"),
    side = optString("side", ExerciseSide.BOTH.name).let {
        runCatching { ExerciseSide.valueOf(it) }.getOrDefault(ExerciseSide.BOTH)
    },
    reps = if (isNull("reps")) null else optInt("reps"),
    kg = if (isNull("kg")) null else optDouble("kg"),
    bodyWeightKg = if (isNull("bodyWeightKg") || !has("bodyWeightKg")) {
        null
    } else {
        optDouble("bodyWeightKg").takeIf { it.isFinite() && it > 0.0 }
    },
    isSkipped = getBoolean("isSkipped"),
    loggedAt = optStringOrNull("loggedAt")?.let { Instant.parse(it) },
)

private fun parseMuscleSet(arr: JSONArray?): Set<Muscle> {
    if (arr == null) return emptySet()
    return (0 until arr.length()).mapNotNull { i ->
        runCatching { Muscle.valueOf(arr.getString(i)) }.getOrNull()
    }.toSet()
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key) || !has(key)) null else optString(key, "").takeIf { it.isNotEmpty() }
