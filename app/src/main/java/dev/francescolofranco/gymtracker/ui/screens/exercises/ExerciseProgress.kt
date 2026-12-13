package dev.francescolofranco.gymtracker.ui.screens.exercises

import dev.francescolofranco.gymtracker.data.db.projections.ExerciseSetRow
import dev.francescolofranco.gymtracker.domain.ExerciseSide
import java.time.Instant

/**
 * Estimated one-rep max via the Epley formula: 1RM = w · (1 + reps / 30). It rises whether you add
 * load OR reps, so it captures progressive overload even when you trade reps for weight (a heavier
 * bar for one or two fewer reps). A true single already *is* a 1RM, so reps ≤ 1 returns the weight
 * unchanged rather than the formula's slight overestimate. It overestimates at very high rep counts
 * but stays monotonic, which is all the trend needs.
 */
fun epley1Rm(kg: Double, reps: Int): Double = when {
    reps <= 1 -> kg
    kg < 0.0 -> kg / (1 + reps / 30.0)
    else -> kg * (1 + reps / 30.0)
}

/** Per-session rollup of one exercise's logged sets — backs the progress chart, verdict, and history. */
data class SessionProgressPoint(
    val sessionId: Long,
    val startedAt: Instant,
    val setsLogged: Int,
    val volumeKg: Double,
    /** Best estimated 1RM across the session's weighted sets; null when nothing was loaded (bodyweight). */
    val bestE1rmKg: Double?,
    /** Weight and reps of the set that produced [bestE1rmKg]; null together with it. */
    val topSetKg: Double?,
    val topSetReps: Int?,
    /** Most reps in any single set this session — the bodyweight headline. */
    val bestReps: Int,
    val totalReps: Int,
    /** Best reps at each exact load and side, so unilateral PRs compare left with left. */
    val bestRepsByLoadAndSide: Map<LoadSideKey, Int>,
    val bestRepsBySide: Map<ExerciseSide, Int>,
)

data class LoadSideKey(val kg: Double, val side: ExerciseSide)

fun effectiveLoadKg(
    rawKg: Double?,
    isNegativeWeight: Boolean,
    bodyWeightKg: Double? = null,
): Double? {
    val kg = rawKg ?: return null
    if (!isNegativeWeight) return kg
    val signedKg = if (kg > 0.0) -kg else kg
    val bw = bodyWeightKg?.takeIf { it.isFinite() && it > 0.0 } ?: return signedKg
    return (bw + signedKg).coerceAtLeast(0.0)
}

fun setVolumeKg(
    rawKg: Double?,
    reps: Int,
    isNegativeWeight: Boolean,
    bodyWeightKg: Double? = null,
): Double {
    if (reps <= 0) return 0.0
    val load = effectiveLoadKg(rawKg, isNegativeWeight, bodyWeightKg) ?: return 0.0
    return load.coerceAtLeast(0.0) * reps
}

/**
 * Collapse the ordered set stream into one point per session, preserving ascending date order
 * (rows are expected oldest-first, as the DAO returns them). Sets with a null or zero weight still
 * count toward volume and reps but are ignored for estimated 1RM and top set (unless assisted).
 */
fun aggregateSessions(
    rows: List<ExerciseSetRow>,
    isNegativeWeight: Boolean = false,
    fallbackBodyWeightKg: Double? = null,
): List<SessionProgressPoint> {
    if (rows.isEmpty()) return emptyList()

    // LinkedHashMap preserves first-seen (oldest) session order.
    val bySession = LinkedHashMap<Long, MutableList<ExerciseSetRow>>()
    rows.forEach { bySession.getOrPut(it.sessionId) { mutableListOf() }.add(it) }

    return bySession.values.map { sessionRows ->
        val first = sessionRows.first()
        var volumeKg = 0.0
        var totalReps = 0
        var bestReps = 0
        var bestE1rm: Double? = null
        var topSetKg: Double? = null
        var topSetReps: Int? = null
        val bestRepsByLoadAndSide = HashMap<LoadSideKey, Int>()
        val bestRepsBySide = HashMap<ExerciseSide, Int>()

        sessionRows.forEach { r ->
            val rawKg = r.kg
            val signedKg = if (isNegativeWeight && rawKg != null && rawKg > 0.0) -rawKg else rawKg
            val bw = r.bodyWeightKg ?: fallbackBodyWeightKg
            volumeKg += setVolumeKg(r.kg, r.reps, isNegativeWeight, bw)
            totalReps += r.reps
            if (r.reps > bestReps) bestReps = r.reps
            bestRepsBySide[r.side] = maxOf(bestRepsBySide[r.side] ?: 0, r.reps)
            if (signedKg != null && (isNegativeWeight || signedKg != 0.0)) {
                val key = LoadSideKey(signedKg, r.side)
                bestRepsByLoadAndSide[key] = maxOf(bestRepsByLoadAndSide[key] ?: 0, r.reps)
                val load = effectiveLoadKg(r.kg, isNegativeWeight, bw)
                if (load != null) {
                    val e1rm = epley1Rm(load, r.reps)
                    val current = bestE1rm
                    if (current == null || e1rm > current) {
                        bestE1rm = e1rm
                        topSetKg = signedKg
                        topSetReps = r.reps
                    }
                }
            }
        }

        SessionProgressPoint(
            sessionId = first.sessionId,
            startedAt = first.sessionStartedAt,
            setsLogged = sessionRows.size,
            volumeKg = volumeKg,
            bestE1rmKg = bestE1rm,
            topSetKg = topSetKg,
            topSetReps = topSetReps,
            bestReps = bestReps,
            totalReps = totalReps,
            bestRepsByLoadAndSide = bestRepsByLoadAndSide,
            bestRepsBySide = bestRepsBySide,
        )
    }
}

/** A metric the progress chart can plot. Weight metrics are in kilograms and convert for display. */
enum class ProgressMetric(val label: String, val isWeight: Boolean) {
    Est1Rm("Est. 1RM", isWeight = true),
    TopSet("Top set", isWeight = true),
    Volume("Volume", isWeight = true),
    BestReps("Best reps", isWeight = false),
    TotalReps("Total reps", isWeight = false),
}

/** Weighted lifts get load-based metrics; assisted adds rep metrics (and volume when BW is known); bodyweight uses reps. */
fun metricsFor(
    isBodyweight: Boolean,
    isNegativeWeight: Boolean = false,
    hasBodyWeight: Boolean = false,
): List<ProgressMetric> = when {
    isBodyweight -> listOf(ProgressMetric.BestReps, ProgressMetric.TotalReps)
    isNegativeWeight && hasBodyWeight -> listOf(
        ProgressMetric.Est1Rm,
        ProgressMetric.TopSet,
        ProgressMetric.Volume,
        ProgressMetric.BestReps,
    )
    isNegativeWeight -> listOf(
        ProgressMetric.Est1Rm,
        ProgressMetric.TopSet,
        ProgressMetric.BestReps,
        ProgressMetric.TotalReps,
    )
    else -> listOf(ProgressMetric.Est1Rm, ProgressMetric.TopSet, ProgressMetric.Volume)
}

/** The metric the overload verdict is judged on: estimated 1RM for weighted lifts, best reps otherwise. */
fun headlineMetric(isBodyweight: Boolean): ProgressMetric =
    if (isBodyweight) ProgressMetric.BestReps else ProgressMetric.Est1Rm

/**
 * Raw value of a metric for one session, or null when the session has no data for it (e.g. an
 * estimated 1RM when nothing was loaded). Weight metrics return kilograms; rep metrics return counts.
 */
fun SessionProgressPoint.valueFor(metric: ProgressMetric): Double? = when (metric) {
    ProgressMetric.Est1Rm -> bestE1rmKg
    ProgressMetric.TopSet -> topSetKg
    ProgressMetric.Volume -> volumeKg
    ProgressMetric.BestReps -> bestReps.toDouble()
    ProgressMetric.TotalReps -> totalReps.toDouble()
}

enum class OverloadTrend { Progressing, Holding, Regressing, NotEnoughData }

data class TrendResult(val trend: OverloadTrend, val percentChange: Double?, val sessions: Int)

enum class PersonalRecordType(val shortLabel: String, val description: String) {
    ESTIMATED_1RM("1RM PR", "Best estimated one-rep max"),
    REPS_AT_WEIGHT("Rep PR", "Most reps at the same weight"),
    SESSION_VOLUME("Volume PR", "Most exercise tonnage in one session"),
    BODYWEIGHT_REPS("Rep PR", "Most reps in one bodyweight set"),
}

data class PersonalRecordSummary(
    val bestE1rmKg: Double?,
    val bestVolumeKg: Double,
    val bestReps: Int,
)

/** Record badges earned chronologically; the first session establishes a baseline, not a PR. */
fun detectPersonalRecords(
    points: List<SessionProgressPoint>,
    isBodyweight: Boolean,
): Map<Long, Set<PersonalRecordType>> {
    var bestE1rm: Double? = null
    var bestVolume = 0.0
    val bestRepsByLoadAndSide = HashMap<LoadSideKey, Int>()
    val bestBodyweightRepsBySide = HashMap<ExerciseSide, Int>()
    val result = LinkedHashMap<Long, Set<PersonalRecordType>>()

    points.forEachIndexed { index, point ->
        val records = linkedSetOf<PersonalRecordType>()
        if (index > 0) {
            if (!isBodyweight && point.bestE1rmKg != null && (bestE1rm == null || point.bestE1rmKg > bestE1rm)) {
                records += PersonalRecordType.ESTIMATED_1RM
            }
            if (point.volumeKg > 0.0 && point.volumeKg > bestVolume) {
                records += PersonalRecordType.SESSION_VOLUME
            }
            if (isBodyweight && point.bestRepsBySide.any { (side, reps) ->
                    bestBodyweightRepsBySide[side]?.let { reps > it } == true
                }
            ) {
                records += PersonalRecordType.BODYWEIGHT_REPS
            }
            if (!isBodyweight && point.bestRepsByLoadAndSide.any { (key, reps) ->
                    bestRepsByLoadAndSide[key]?.let { reps > it } == true
                }
            ) {
                records += PersonalRecordType.REPS_AT_WEIGHT
            }
        }
        result[point.sessionId] = records
        if (point.bestE1rmKg != null) {
            bestE1rm = bestE1rm?.let { maxOf(it, point.bestE1rmKg) } ?: point.bestE1rmKg
        }
        bestVolume = maxOf(bestVolume, point.volumeKg)
        point.bestRepsByLoadAndSide.forEach { (key, reps) ->
            bestRepsByLoadAndSide[key] = maxOf(bestRepsByLoadAndSide[key] ?: 0, reps)
        }
        point.bestRepsBySide.forEach { (side, reps) ->
            bestBodyweightRepsBySide[side] = maxOf(bestBodyweightRepsBySide[side] ?: 0, reps)
        }
    }
    return result
}

fun personalRecordSummary(points: List<SessionProgressPoint>): PersonalRecordSummary = PersonalRecordSummary(
    bestE1rmKg = points.mapNotNull { it.bestE1rmKg }.maxOrNull(),
    bestVolumeKg = points.maxOfOrNull { it.volumeKg } ?: 0.0,
    bestReps = points.maxOfOrNull { it.bestReps } ?: 0,
)

/** ±0.5% per session counts as "holding steady" rather than a real trend. */
private const val TREND_DEADBAND = 0.005

/**
 * Classify a progress series (oldest first). Fits a least-squares line over the session index and
 * compares its slope — expressed as a fraction of the series mean per session — to a small deadband.
 * Needs at least three points to call a trend. [TrendResult.percentChange] is the first→last change
 * in percent (null when the first value is zero).
 */
fun overloadTrend(values: List<Double>): TrendResult {
    val n = values.size
    if (n < 3) return TrendResult(OverloadTrend.NotEnoughData, null, n)

    val percentChange =
        if (values.first() != 0.0) (values.last() - values.first()) / kotlin.math.abs(values.first()) * 100 else null
    val mean = values.average()
    if (mean == 0.0) return TrendResult(OverloadTrend.Holding, percentChange, n)

    val xMean = (n - 1) / 2.0
    var num = 0.0
    var den = 0.0
    values.forEachIndexed { i, v ->
        val dx = i - xMean
        num += dx * (v - mean)
        den += dx * dx
    }
    val slope = if (den == 0.0) 0.0 else num / den
    val relSlope = slope / kotlin.math.abs(mean)
    val trend = when {
        relSlope > TREND_DEADBAND -> OverloadTrend.Progressing
        relSlope < -TREND_DEADBAND -> OverloadTrend.Regressing
        else -> OverloadTrend.Holding
    }
    return TrendResult(trend, percentChange, n)
}
