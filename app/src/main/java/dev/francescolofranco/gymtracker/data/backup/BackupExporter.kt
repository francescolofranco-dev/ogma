package dev.francescolofranco.gymtracker.data.backup

import dev.francescolofranco.gymtracker.data.db.dao.ExerciseDao
import dev.francescolofranco.gymtracker.data.db.dao.SessionDao
import dev.francescolofranco.gymtracker.data.db.dao.SetLogDao
import dev.francescolofranco.gymtracker.data.db.dao.TemplateDao
import dev.francescolofranco.gymtracker.data.db.entities.ExerciseEntity
import dev.francescolofranco.gymtracker.data.db.entities.SessionEntity
import dev.francescolofranco.gymtracker.data.db.entities.SessionExerciseEntity
import dev.francescolofranco.gymtracker.data.db.entities.SetLogEntity
import dev.francescolofranco.gymtracker.data.db.entities.TemplateEntity
import dev.francescolofranco.gymtracker.data.db.entities.TemplateExerciseEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

data class BackupExport(
    val json: String,
    val contentHash: String,
)

@Singleton
open class BackupExporter @Inject constructor(
    private val exerciseDao: ExerciseDao,
    private val templateDao: TemplateDao,
    private val sessionDao: SessionDao,
    private val setLogDao: SetLogDao,
) {

    open suspend fun exportToJson(): String = export().json

    open suspend fun export(exportedAt: Instant = Instant.now()): BackupExport {
        val root = JSONObject()
        root.put(BackupSchema.K_SCHEMA_VERSION, BackupSchema.CURRENT_SCHEMA_VERSION)
        root.put(BackupSchema.K_EXPORTED_AT, exportedAt.toString())
        root.put(BackupSchema.K_EXERCISES, JSONArray(exerciseDao.all().map { it.toJson() }))
        root.put(BackupSchema.K_TEMPLATES, JSONArray(templateDao.all().map { it.toJson() }))
        root.put(BackupSchema.K_TEMPLATE_EXERCISES, JSONArray(templateDao.allTemplateExercises().map { it.toJson() }))
        root.put(BackupSchema.K_SESSIONS, JSONArray(sessionDao.allSessions().map { it.toJson() }))
        root.put(BackupSchema.K_SESSION_EXERCISES, JSONArray(sessionDao.allSessionExercises().map { it.toJson() }))
        root.put(BackupSchema.K_SET_LOGS, JSONArray(setLogDao.all().map { it.toJson() }))

        val json = root.toString(2)
        val contentHash = computeContentHash(json)
        return BackupExport(json = json, contentHash = contentHash)
    }

    companion object {
        fun computeContentHash(json: String): String {
            val root = JSONObject(json)
            root.remove(BackupSchema.K_EXPORTED_AT)
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(root.toString().toByteArray(Charsets.UTF_8))
            return hashBytes.joinToString("") { "%02x".format(it) }
        }
    }
}

private fun ExerciseEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("primaryMuscles", JSONArray(primaryMuscles.map { it.name }))
    put("secondaryMuscles", JSONArray(secondaryMuscles.map { it.name }))
    put("targetSets", targetSets)
    put("repRangeMin", repRangeMin)
    put("repRangeMax", repRangeMax)
    put("isBodyweight", isBodyweight)
    put("isUnilateral", isUnilateral)
    put("isWeightPerSide", isWeightPerSide)
    put("isNegativeWeight", isNegativeWeight)
    put("createdAt", createdAt.toString())
    put("deletedAt", deletedAt?.toString() ?: JSONObject.NULL)
}

private fun TemplateEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("createdAt", createdAt.toString())
}

private fun TemplateExerciseEntity.toJson(): JSONObject = JSONObject().apply {
    put("templateId", templateId)
    put("exerciseId", exerciseId)
    put("orderInTemplate", orderInTemplate)
}

private fun SessionEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("startedAt", startedAt.toString())
    put("endedAt", endedAt?.toString() ?: JSONObject.NULL)
    put("notes", notes ?: JSONObject.NULL)
    put("templateId", templateId ?: JSONObject.NULL)
    put("acceptedAt", acceptedAt?.toString() ?: JSONObject.NULL)
}

private fun SessionExerciseEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("sessionId", sessionId)
    put("exerciseId", exerciseId)
    put("orderInSession", orderInSession)
    put("notes", notes ?: JSONObject.NULL)
    put("pinnedNotes", pinnedNotes ?: JSONObject.NULL)
    put("noteCarryForward", noteCarryForward)
    put("isSkipped", isSkipped)
    supersetLeadId?.let { put("supersetLeadId", it) }
}

private fun SetLogEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("sessionExerciseId", sessionExerciseId)
    put("setNumber", setNumber)
    put("side", side.name)
    put("reps", reps ?: JSONObject.NULL)
    put("kg", kg ?: JSONObject.NULL)
    put("bodyWeightKg", bodyWeightKg ?: JSONObject.NULL)
    put("isSkipped", isSkipped)
    put("loggedAt", loggedAt?.toString() ?: JSONObject.NULL)
}
