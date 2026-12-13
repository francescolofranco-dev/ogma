package dev.francescolofranco.gymtracker.ui.screens.sessions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.francescolofranco.gymtracker.data.db.projections.SessionExerciseDetail
import dev.francescolofranco.gymtracker.domain.ExerciseSide
import dev.francescolofranco.gymtracker.domain.WeightUnit
import dev.francescolofranco.gymtracker.domain.sortedTopToBottom
import dev.francescolofranco.gymtracker.ui.components.GymIcons
import dev.francescolofranco.gymtracker.ui.components.Loadable
import dev.francescolofranco.gymtracker.ui.components.LoadingPane
import dev.francescolofranco.gymtracker.ui.motion.GymMotion
import dev.francescolofranco.gymtracker.ui.components.ErrorPane
import dev.francescolofranco.gymtracker.ui.screens.exercises.PersonalRecordType
import dev.francescolofranco.gymtracker.ui.screens.exercises.setVolumeKg
import dev.francescolofranco.gymtracker.ui.theme.BrandLime
import dev.francescolofranco.gymtracker.ui.theme.DarkOnPrimary
import dev.francescolofranco.gymtracker.ui.theme.DestructiveCoral
import dev.francescolofranco.gymtracker.ui.theme.EditorialBorder
import dev.francescolofranco.gymtracker.ui.theme.MutedOlive
import dev.francescolofranco.gymtracker.ui.theme.OliveSubtext
import dev.francescolofranco.gymtracker.ui.theme.SlateSubtext
import dev.francescolofranco.gymtracker.ui.theme.SurfaceBase
import dev.francescolofranco.gymtracker.ui.theme.SurfaceCard
import dev.francescolofranco.gymtracker.ui.theme.SurfaceControl
import dev.francescolofranco.gymtracker.ui.theme.SurfaceDeep
import dev.francescolofranco.gymtracker.ui.theme.SurfaceElevated
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveSessionScreen(
    onExit: () -> Unit,
    onCompleted: (Long) -> Unit,
    onOpenExerciseStats: (Long) -> Unit,
    viewModel: ActiveSessionViewModel = hiltViewModel(),
) {
    val loadableContent by viewModel.content.collectAsStateWithLifecycle()
    val content = (loadableContent as? Loadable.Ready)?.value
    val session = content?.session
    val details = content?.details.orEmpty()
    val unit = content?.unit ?: WeightUnit.KG
    val hints by viewModel.hints.collectAsStateWithLifecycle()
    val personalRecords by viewModel.personalRecords.collectAsStateWithLifecycle()
    val keepScreenOn = content?.keepScreenOn ?: false
    val bodyWeightKg = content?.bodyWeightKg

    (loadableContent as? Loadable.Error)?.let {
        ErrorPane(it.message, viewModel::retry)
        return
    }

    var showPicker by remember { mutableStateOf(false) }
    var showWorkoutActions by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var sessionNotesEditor by remember { mutableStateOf(false) }
    var exerciseNotesTarget by remember { mutableStateOf<SessionExerciseDetail?>(null) }
    val blocks = remember(details) { details.workoutExerciseBlocks() }
    val pairableExercises = remember(blocks) { blocks.filter { it.canPair }.map { it.lead } }
    var pairingLeadId by rememberSaveable { mutableStateOf<Long?>(null) }
    var supersetToShow by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        var snackbarJob: Job? = null
        viewModel.events.collect { event ->
            when (event) {
                ActiveSessionViewModel.Event.Exit -> onExit()
                is ActiveSessionViewModel.Event.OpenCompleted -> onCompleted(event.sessionId)
                is ActiveSessionViewModel.Event.SupersetCreated -> {
                    supersetToShow = event.leadId
                    snackbarJob?.cancel()
                    snackbarJob = launch {
                        val result = snackbar.showSnackbar(
                            message = "Superset created",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            if (supersetToShow == event.leadId) supersetToShow = null
                            viewModel.removeSuperset(event.leadId, event.partnerId)
                        }
                    }
                }
                ActiveSessionViewModel.Event.SupersetUnavailable -> {
                    snackbarJob?.cancel()
                    snackbarJob = launch { snackbar.showSnackbar("These exercises can no longer be paired") }
                }
            }
        }
    }

    var wasWorkoutComplete by rememberSaveable { mutableStateOf(false) }
    var showCompletionPrompt by rememberSaveable { mutableStateOf(false) }
    val workoutComplete = session?.acceptedAt != null && session.endedAt == null &&
        details.isWorkoutComplete()
    LaunchedEffect(content) {
        // Loading/retry gaps must not reset a dismissed prompt.
        if (content == null) return@LaunchedEffect
        if (workoutComplete && !wasWorkoutComplete) showCompletionPrompt = true
        if (!workoutComplete) showCompletionPrompt = false
        wasWorkoutComplete = workoutComplete
    }

    // Honour the "keep screen on during session" pref. Adds the FLAG_KEEP_SCREEN_ON window
    // flag while this screen is mounted AND the toggle is on; cleared on dispose so leaving
    // the screen lets the device sleep normally.
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(keepScreenOn) {
        val window = (view.context as? android.app.Activity)?.window
        if (keepScreenOn && window != null) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val plannedTotal = remember(details) {
        details
            .filter { !it.sessionExercise.isSkipped }
            .sumOf { d -> d.setLogs.count { !it.isSkipped } }
    }
    val loggedTotal = remember(details) {
        details
            .filter { !it.sessionExercise.isSkipped }
            .sumOf { d -> d.setLogs.count { it.loggedAt != null && it.reps != null && !it.isSkipped } }
    }
    val progressPct = remember(plannedTotal, loggedTotal) {
        if (plannedTotal == 0) 0 else (loggedTotal * 100 / plannedTotal).coerceIn(0, 100)
    }
    val totalVolumeKg = remember(details, bodyWeightKg) {
        details
            .filter { !it.sessionExercise.isSkipped }
            .sumOf { d ->
                d.setLogs
                    .filter { it.loggedAt != null && it.reps != null && !it.isSkipped }
                    .sumOf { set ->
                        setVolumeKg(
                            rawKg = set.kg,
                            reps = set.reps ?: 0,
                            isNegativeWeight = d.exercise.isNegativeWeight,
                            bodyWeightKg = set.bodyWeightKg ?: bodyWeightKg,
                        )
                    }
            }
    }

    Scaffold(
        containerColor = SurfaceDeep,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(modifier = Modifier.background(SurfaceBase)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SurfaceBase,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    title = {
                        Column {
                            Text(
                                text = "ACTIVE WORKOUT",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                ),
                            )
                            Text(
                                text = sessionProgressLabel(progressPct, details.size),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = MutedOlive,
                            )
                        }
                    },
                    actions = {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(38.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SurfaceElevated)
                                .border(1.dp, EditorialBorder, RoundedCornerShape(4.dp))
                                .clickable(
                                    enabled = content != null,
                                    role = Role.Button,
                                    onClick = { sessionNotesEditor = true },
                                ),
                        ) {
                            Icon(
                                imageVector = GymIcons.Notes,
                                contentDescription = "Session notes",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                )
                HorizontalDivider(color = EditorialBorder, thickness = 1.dp)
            }
        },
        bottomBar = {
            if (content != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceBase)
                        .navigationBarsPadding(),
                ) {
                    HorizontalDivider(color = EditorialBorder, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { showPicker = true },
                            shape = RoundedCornerShape(2.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SurfaceElevated,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(1.dp, EditorialBorder, RoundedCornerShape(2.dp)),
                        ) {
                            Icon(
                                imageVector = GymIcons.Add,
                                contentDescription = null,
                                tint = BrandLime,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "ADD EXERCISE",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                            )
                        }
                        IconButton(
                            onClick = { showWorkoutActions = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(SurfaceCard)
                                .border(1.dp, EditorialBorder, RoundedCornerShape(2.dp)),
                        ) {
                            Icon(
                                imageVector = GymIcons.MoreVertical,
                                contentDescription = "Workout actions",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (content == null) {
            LoadingPane(modifier = Modifier.padding(padding))
            return@Scaffold
        }
        val isDraft = session?.acceptedAt == null
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SurfaceDeep)
                .padding(padding),
        ) {
            // Draft state shows a prominent "Start workout" CTA in place of the timer pill —
            // the timer can't start until the session is accepted. Disabled until at least one
            // exercise has been picked, otherwise there's nothing to start.
            AnimatedContent(
                targetState = isDraft,
                transitionSpec = {
                    ((fadeIn(tween(GymMotion.Standard, easing = GymMotion.EmphasizedEasing)) +
                        slideInVertically(tween(GymMotion.Standard, easing = GymMotion.EmphasizedEasing)) { it / 3 })
                        .togetherWith(
                            fadeOut(tween(GymMotion.Quick, easing = GymMotion.ExitEasing)) +
                                slideOutVertically(tween(GymMotion.Quick, easing = GymMotion.ExitEasing)) { -it / 4 },
                        )) using SizeTransform(clip = false)
                },
                label = "session-header",
            ) { draft ->
                if (draft) {
                    StartWorkoutBanner(
                        enabled = details.isNotEmpty(),
                        onStart = { viewModel.acceptSession() },
                    )
                } else {
                    ActiveSessionMetricsBand(
                        loggedSets = loggedTotal,
                        plannedSets = plannedTotal,
                        totalVolumeKg = totalVolumeKg,
                        unit = unit,
                    )
                }
            }

            if (details.isEmpty()) {
                EmptyActiveSession(modifier = Modifier.fillMaxSize())
                return@Column
            }

            val reorder = rememberSessionExerciseDrag(blocks, viewModel::reorderExercises)
            val orderedBlocks = reorder.orderedBlocks(blocks)
            val hasSessionNotes = session?.notes?.isNotBlank() == true
            LaunchedEffect(supersetToShow, orderedBlocks, hasSessionNotes) {
                val id = supersetToShow ?: return@LaunchedEffect
                val index = orderedBlocks.indexOfFirst { it.id == id && it.partner != null }
                if (index != -1) {
                    val notesItems = if (hasSessionNotes) 2 else 0
                    val headerIndex = notesItems + orderedBlocks.take(index).sumOf { it.itemCount }
                    reorder.listState.animateScrollToItem(headerIndex)
                    supersetToShow = null
                }
            }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = reorder.listState,
                    modifier = Modifier.fillMaxSize().then(reorder.gestures),
                    // Extra bottom space so the last set's ✓ scrolls clear of the FAB instead of
                    // being permanently obscured by it.
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
                ) {
                    session?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                        item(key = "session-notes", contentType = "session-notes") {
                            SessionNotesPreview(notes = notes, onEdit = { sessionNotesEditor = true })
                        }
                        item(key = "session-notes-gap", contentType = "gap") {
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                    orderedBlocks.forEach { block ->
                        exerciseSection(
                            block = block,
                            headerModifier = reorder.headerModifier(block.id),
                            bodyModifier = reorder.bodyModifier(block.id),
                            footerModifier = reorder.footerModifier(block.id),
                            unit = unit,
                            hints = hints.byExerciseId,
                            personalRecords = personalRecords,
                            editable = true,
                            onCommitSet = { setLogId, reps, kg -> viewModel.logSet(setLogId, reps, kg) },
                            onUncommitSet = { setLogId -> viewModel.unlogSet(setLogId) },
                            onDraftSet = { id, setLogId, reps, kg, kgExplicit ->
                                viewModel.saveSetDraft(id, setLogId, reps, kg, kgExplicit)
                            },
                            onToggleSetSkipped = { setLogId, currentlySkipped ->
                                viewModel.toggleSetSkipped(setLogId, currentlySkipped)
                            },
                            onSkipExercise = { detail, skipped ->
                                viewModel.setExerciseSkipped(detail.sessionExercise.id, skipped)
                            },
                            onEditExerciseNotes = { exerciseNotesTarget = it },
                            onRemoveExercise = { viewModel.removeSessionExercise(it.sessionExercise.id) },
                            onOpenExerciseStats = onOpenExerciseStats,
                            onCreateSuperset = if (block.canPair && pairableExercises.size > 1) {
                                { pairingLeadId = block.id }
                            } else {
                                null
                            },
                            onRemoveSuperset = block.partner?.let { partner ->
                                {
                                    snackbar.currentSnackbarData?.dismiss()
                                    if (supersetToShow == block.id) supersetToShow = null
                                    viewModel.removeSuperset(block.id, partner.sessionExercise.id)
                                }
                            },
                        )
                    }
                }
                SessionExerciseDragPreview(reorder, orderedBlocks)
            }
        }
    }

    pairableExercises.firstOrNull { it.sessionExercise.id == pairingLeadId }?.let { lead ->
        val choices = pairableExercises.filter { it.sessionExercise.id != pairingLeadId }
        if (choices.isNotEmpty()) {
            SupersetPartnerSheet(
                lead = lead,
                choices = choices,
                onPick = { partnerId ->
                    pairingLeadId = null
                    viewModel.createSuperset(lead.sessionExercise.id, partnerId)
                },
                onDismiss = { pairingLeadId = null },
            )
        }
    }

    if (showPicker) {
        ExercisePickerSheet(
            excludeIds = details.map { it.exercise.id }.toSet(),
            onDismiss = { showPicker = false },
            onPick = { e -> viewModel.addExercise(e.id) },
            onUnpick = { e -> viewModel.removeExercise(e.id) },
        )
    }

    if (showWorkoutActions) {
        WorkoutActionsSheet(
            loggedSets = loggedTotal,
            plannedSets = plannedTotal,
            hasNotes = !session?.notes.isNullOrBlank(),
            onDismiss = { showWorkoutActions = false },
            onOpenNotes = {
                showWorkoutActions = false
                sessionNotesEditor = true
            },
            onEndWorkout = {
                showWorkoutActions = false
                confirmEnd = true
            },
            onDiscardWorkout = {
                showWorkoutActions = false
                confirmDiscard = true
            },
        )
    }

    if (showCompletionPrompt && workoutComplete) {
        AlertDialog(
            onDismissRequest = { showCompletionPrompt = false },
            shape = dev.francescolofranco.gymtracker.ui.theme.DialogShape,
            title = { Text("Congrats 🎉") },
            text = { Text("You've finished all your exercises! Ready to complete and save your workout?") },
            confirmButton = {
                TextButton(onClick = {
                    showCompletionPrompt = false
                    viewModel.endSession()
                }) { Text("Complete & save") }
            },
            dismissButton = {
                TextButton(onClick = { showCompletionPrompt = false }) { Text("Keep training") }
            },
        )
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            shape = dev.francescolofranco.gymtracker.ui.theme.DialogShape,
            title = { Text("End workout?") },
            text = {
                val remainingSets = (plannedTotal - loggedTotal).coerceAtLeast(0)
                Text(
                    if (remainingSets > 0) {
                        val setsLabel = if (remainingSets == 1) "set" else "sets"
                        "You have $remainingSets $setsLabel remaining. Your completed sets will be saved."
                    } else {
                        "Your completed sets will be saved."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    viewModel.endSession()
                }) { Text("End workout") }
            },
            dismissButton = {
                TextButton(onClick = { confirmEnd = false }) { Text("Keep training") }
            },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            shape = dev.francescolofranco.gymtracker.ui.theme.DialogShape,
            title = { Text("Discard workout?") },
            text = { Text("This will delete this workout and all sets entered so far without logging it.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    viewModel.discardSession()
                }) {
                    Text("Discard", color = DestructiveCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Cancel") }
            },
        )
    }

    if (sessionNotesEditor) {
        NotesDialog(
            title = "Session notes",
            initial = session?.notes.orEmpty(),
            onCancel = { sessionNotesEditor = false },
            onConfirm = {
                viewModel.setSessionNotes(it)
                sessionNotesEditor = false
            },
        )
    }

    exerciseNotesTarget?.let { target ->
        ExerciseNoteSheet(
            exerciseName = target.exercise.name,
            initial = target.sessionExercise.notes.orEmpty(),
            initialPinned = target.sessionExercise.pinnedNotes.orEmpty(),
            onCancel = { exerciseNotesTarget = null },
            onConfirm = { notes, pinnedNotes ->
                viewModel.setExerciseNote(target.sessionExercise.id, notes, pinnedNotes)
                exerciseNotesTarget = null
            },
        )
    }
}

private fun AnimatedContentTransitionScope<*>.rollingCounterTransform(increasing: Boolean): ContentTransform {
    val direction = if (increasing) -1 else 1
    return (slideInVertically(tween(GymMotion.Quick, easing = GymMotion.EmphasizedEasing)) { direction * it / 2 } +
        fadeIn(tween(GymMotion.Quick, easing = GymMotion.EmphasizedEasing)))
        .togetherWith(
            slideOutVertically(tween(GymMotion.Quick, easing = GymMotion.ExitEasing)) { -direction * it / 2 } +
                fadeOut(tween(GymMotion.Quick, easing = GymMotion.ExitEasing)),
        ) using SizeTransform(clip = false)
}

@Composable
private fun ActiveSessionMetricsBand(
    loggedSets: Int,
    plannedSets: Int,
    totalVolumeKg: Double,
    unit: WeightUnit,
) {
    val convertedVolume = convertFromKg(totalVolumeKg, unit).roundToInt()
    Column(modifier = Modifier.fillMaxWidth().background(SurfaceBase)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimerPill(
                modifier = Modifier.weight(1.1f),
                compact = true,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SurfaceCard)
                    .border(1.dp, EditorialBorder, RoundedCornerShape(2.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "PROGRESS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 0.72.sp,
                    ),
                    color = MutedOlive,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AnimatedContent(
                        targetState = loggedSets,
                        transitionSpec = { rollingCounterTransform(targetState >= initialState) },
                        label = "logged-sets-counter",
                    ) { count ->
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = BrandLime,
                        )
                    }
                    Text(
                        text = "/ $plannedSets SETS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = SlateSubtext,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SurfaceCard)
                    .border(1.dp, EditorialBorder, RoundedCornerShape(2.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "TOTAL VOL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 0.72.sp,
                    ),
                    color = MutedOlive,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AnimatedContent(
                        targetState = convertedVolume,
                        transitionSpec = { rollingCounterTransform(targetState >= initialState) },
                        label = "total-volume-counter",
                    ) { vol ->
                        val formattedVol = remember(vol) {
                            NumberFormat.getIntegerInstance(Locale.US).format(vol)
                        }
                        Text(
                            text = formattedVol,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = unit.label().uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = SlateSubtext,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = EditorialBorder, thickness = 1.dp)
    }
}

/**
 * Replaces the timer pill while the session is still a draft. Until the user taps Start
 * workout the session is invisible from the home screen banner and the past list, so this
 * banner is the only place that acknowledges work is in progress.
 */
@Composable
private fun StartWorkoutBanner(enabled: Boolean, onStart: () -> Unit) {
    Button(
        onClick = onStart,
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BrandLime,
            contentColor = DarkOnPrimary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(64.dp),
    ) {
        Icon(
            imageVector = GymIcons.Play,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = "START WORKOUT",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
            )
            Text(
                text = if (enabled) "Begins the timer and counts this in your history."
                else "Pick an exercise first.",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun EmptyActiveSession(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = GymIcons.Dumbbell,
            contentDescription = null,
            tint = BrandLime,
        )
        Text(text = "EMPTY SESSION", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "Tap Add exercise to add the first one.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SessionNotesPreview(notes: String, onEdit: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(SurfaceCard)
            .border(1.dp, EditorialBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onEdit)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "SESSION NOTES",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                ),
                color = BrandLime,
            )
            Text(text = notes, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun exerciseCountLabel(count: Int): String =
    "$count exercise${if (count == 1) "" else "s"}"

private fun sessionProgressLabel(progressPct: Int, exerciseCount: Int): String =
    if (exerciseCount == 0) exerciseCountLabel(0) else "$progressPct% · ${exerciseCountLabel(exerciseCount)}"

@Composable
private fun Modifier.completionRail(isComplete: Boolean): Modifier {
    val surface = SurfaceCard
    return if (isComplete) {
        background(BrandLime)
            .padding(start = 3.dp)
            .background(surface)
    } else {
        background(surface)
    }
}

/**
 * Keeps each set in a keyed lazy item so even a long superset can prefetch one row at a time.
 */
internal fun LazyListScope.exerciseSection(
    block: WorkoutExerciseBlock,
    headerModifier: Modifier,
    bodyModifier: Modifier,
    footerModifier: Modifier,
    unit: WeightUnit,
    hints: Map<Long, List<HintRow>>,
    personalRecords: Map<Long, Set<PersonalRecordType>> = emptyMap(),
    editable: Boolean,
    onCommitSet: (setLogId: Long, reps: Int, kg: Double) -> Unit,
    onUncommitSet: (setLogId: Long) -> Unit,
    onDraftSet: (sessionExerciseId: Long, setLogId: Long, reps: Int?, kg: Double?, kgExplicit: Boolean) -> Unit,
    onToggleSetSkipped: (setLogId: Long, currentlySkipped: Boolean) -> Unit,
    onSkipExercise: (SessionExerciseDetail, Boolean) -> Unit,
    onEditExerciseNotes: (SessionExerciseDetail) -> Unit,
    onRemoveExercise: ((SessionExerciseDetail) -> Unit)?,
    onOpenExerciseStats: (Long) -> Unit,
    onCreateSuperset: (() -> Unit)? = null,
    onRemoveSuperset: (() -> Unit)? = null,
) {
    val rows = block.rows
    val isSuperset = block.partner != null
    val sectionId = block.id
    val completeExercises = block.exercises.filter { detail ->
        val planned = detail.setLogs.filterNot { it.isSkipped }
        !detail.sessionExercise.isSkipped && planned.isNotEmpty() &&
            planned.all { it.loggedAt != null && it.reps != null }
    }
    val isComplete = completeExercises.size == block.exercises.size

    item(
        key = "exercise-$sectionId-header",
        contentType = "exercise-header",
    ) {
        Column(
            modifier = Modifier
                .animateItem(
                    fadeInSpec = GymMotion.ItemFadeIn,
                    placementSpec = GymMotion.ItemPlacement,
                    fadeOutSpec = GymMotion.ItemFadeOut,
                )
                .then(headerModifier),
        ) {
            if (isSuperset) SupersetHeader(onRemoveSuperset)
            for (detail in block.exercises) {
                val plannedSets = detail.setLogs.count { !it.isSkipped }
                val loggedSets = detail.setLogs.count { it.loggedAt != null && it.reps != null && !it.isSkipped }
                ExerciseSectionHeader(
                    detail = detail,
                    hints = hints[detail.exercise.id].orEmpty(),
                    personalRecords = personalRecords[detail.exercise.id].orEmpty(),
                    isComplete = detail in completeExercises,
                    incomplete = !detail.sessionExercise.isSkipped && loggedSets < plannedSets,
                    loggedSets = loggedSets,
                    hasSets = rows.isNotEmpty(),
                    editable = editable,
                    onSkipExercise = { onSkipExercise(detail, it) },
                    onEditExerciseNotes = { onEditExerciseNotes(detail) },
                    onRemoveExercise = onRemoveExercise?.let { remove -> { remove(detail) } },
                    onOpenExerciseStats = { onOpenExerciseStats(detail.exercise.id) },
                    onCreateSuperset = onCreateSuperset,
                    isSupersetMember = isSuperset,
                )
            }
        }
    }

    if (rows.isNotEmpty()) {
        item(
            key = "exercise-$sectionId-columns",
            contentType = "set-columns",
        ) {
            Column(
                modifier = Modifier
                    .animateItem(
                        fadeInSpec = GymMotion.ItemFadeIn,
                        placementSpec = GymMotion.ItemPlacement,
                        fadeOutSpec = GymMotion.ItemFadeOut,
                    )
                    .then(bodyModifier)
                    .fillMaxWidth()
                    .completionRail(isComplete)
                    .border(width = 1.dp, color = EditorialBorder),
            ) {
                SetTableHeader()
            }
        }

        itemsIndexed(
            items = rows,
            key = { _, row -> "set-${row.log.id}" },
            contentType = { index, _ -> if (index == rows.lastIndex) "set-row-last" else "set-row" },
        ) { index, (detail, log) ->
            val exercise = detail.exercise
            val hint = hints[exercise.id]?.firstOrNull { it.setNumber == log.setNumber && it.side == log.side }
            val previous = rows.getOrNull(index - 1)
            val startsRound = previous?.log?.setNumber != log.setNumber
            val startsExercise = startsRound || previous.exercise.sessionExercise.id != detail.sessionExercise.id
            val isLast = index == rows.lastIndex
            val shape = if (isLast) {
                RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)
            } else {
                RoundedCornerShape(0.dp)
            }
            Column(
                modifier = Modifier
                    .animateItem(
                        fadeInSpec = GymMotion.ItemFadeIn,
                        placementSpec = GymMotion.ItemPlacement,
                        fadeOutSpec = GymMotion.ItemFadeOut,
                    )
                    .then(bodyModifier)
                    .fillMaxWidth()
                    .clip(shape)
                    .completionRail(isComplete)
                    .border(1.dp, EditorialBorder, shape),
            ) {
                if (isSuperset && startsExercise) {
                    SupersetSetLabel(
                        exerciseName = exercise.name,
                        round = log.setNumber.takeIf { startsRound },
                        active = editable && log.id == block.nextSetId,
                    )
                }
                SetRow(
                    state = SetRowState(
                        log = log,
                        targetReps = exercise.repRangeMin..exercise.repRangeMax,
                        isBodyweight = exercise.isBodyweight,
                        isNegativeWeight = exercise.isNegativeWeight,
                        unit = unit,
                        hintReps = hint?.reps,
                        hintKg = hint?.kg,
                        isActive = editable && log.id == block.nextSetId,
                        showBilateralLabel = detail.setLogs.any { it.side != ExerciseSide.BOTH },
                    ),
                    onCommit = { reps, kg -> onCommitSet(log.id, reps, kg) },
                    onUncommit = { onUncommitSet(log.id) },
                    onDraft = { reps, kg, kgExplicit -> onDraftSet(detail.sessionExercise.id, log.id, reps, kg, kgExplicit) },
                    onSkipToggle = { onToggleSetSkipped(log.id, log.isSkipped) },
                    editable = editable,
                )
            }
        }
    }

    item(
        key = "exercise-$sectionId-gap",
        contentType = "gap",
    ) {
        Spacer(
            Modifier
                .animateItem(
                    fadeInSpec = GymMotion.ItemFadeIn,
                    placementSpec = GymMotion.ItemPlacement,
                    fadeOutSpec = GymMotion.ItemFadeOut,
                )
                .then(footerModifier)
                .fillMaxWidth()
                .height(12.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseSectionHeader(
    detail: SessionExerciseDetail,
    hints: List<HintRow>,
    personalRecords: Set<PersonalRecordType>,
    isComplete: Boolean,
    incomplete: Boolean,
    loggedSets: Int,
    hasSets: Boolean,
    editable: Boolean,
    onSkipExercise: (skipped: Boolean) -> Unit,
    onEditExerciseNotes: () -> Unit,
    onRemoveExercise: (() -> Unit)?,
    onOpenExerciseStats: () -> Unit,
    onCreateSuperset: (() -> Unit)?,
    isSupersetMember: Boolean,
) {
    val exercise = detail.exercise
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = if (isSupersetMember) {
        RoundedCornerShape(0.dp)
    } else if (hasSets) {
        RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    } else {
        RoundedCornerShape(4.dp)
    }
    val pinnedNote = detail.sessionExercise.pinnedNotes?.takeIf { it.isNotBlank() }
    val sessionNote = detail.sessionExercise.notes?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SurfaceElevated)
            .border(1.dp, EditorialBorder, shape)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ExerciseNameAndBadges(
                    name = exercise.name,
                    isComplete = isComplete,
                    isFirstTime = hints.isEmpty(),
                    personalRecords = personalRecords,
                )
                Text(
                    text = buildList {
                        add(exercise.primaryMuscles.sortedTopToBottom().joinToString(" + ") { it.displayName })
                        if (exercise.isBodyweight) add("BW")
                        if (exercise.isNegativeWeight) add("Assisted")
                        add(detail.setPlanLabel())
                        if (detail.sessionExercise.isSkipped) add("Skipped")
                        else if (incomplete) add(if (loggedSets == 0) "No sets logged yet" else "Incomplete")
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = OliveSubtext,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SurfaceControl)
                    .border(1.dp, EditorialBorder, RoundedCornerShape(2.dp))
                    .clickable(
                        role = Role.Button,
                        onClick = onOpenExerciseStats,
                    ),
            ) {
                Icon(
                    imageVector = GymIcons.BarChart,
                    contentDescription = "Exercise stats",
                    tint = SlateSubtext,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(SurfaceControl)
                        .border(1.dp, EditorialBorder, RoundedCornerShape(2.dp))
                        .clickable(
                            role = Role.Button,
                            onClick = { menuExpanded = true },
                        ),
                ) {
                    Icon(
                        imageVector = GymIcons.MoreVertical,
                        contentDescription = "Exercise options",
                        tint = SlateSubtext,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (onCreateSuperset != null) {
                        DropdownMenuItem(
                            text = { Text("Create superset") },
                            leadingIcon = { Icon(GymIcons.Link, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onCreateSuperset()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("View stats") },
                        leadingIcon = { Icon(GymIcons.BarChart, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenExerciseStats()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (detail.sessionExercise.isSkipped) "Unskip" else "Skip exercise") },
                        leadingIcon = { Icon(GymIcons.Skip, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onSkipExercise(!detail.sessionExercise.isSkipped)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                when {
                                    detail.sessionExercise.notes.isNullOrBlank() &&
                                        detail.sessionExercise.pinnedNotes.isNullOrBlank() -> "Add notes"
                                    else -> "Edit notes"
                                },
                            )
                        },
                        leadingIcon = { Icon(GymIcons.EditNote, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEditExerciseNotes()
                        },
                    )
                    if (editable && onRemoveExercise != null) {
                        DropdownMenuItem(
                            text = { Text("Remove from session") },
                            onClick = {
                                menuExpanded = false
                                onRemoveExercise()
                            },
                        )
                    }
                }
            }
        }
        if (pinnedNote != null) {
            InlineExerciseNoteCallout(
                label = "SETUP",
                text = pinnedNote,
                accentColor = BrandLime,
                icon = GymIcons.Pin,
                onClick = onEditExerciseNotes,
            )
        }
        if (sessionNote != null) {
            InlineExerciseNoteCallout(
                label = if (!detail.sessionExercise.noteCarryForward) "PREVIOUS NOTE" else "SESSION NOTE",
                text = sessionNote,
                accentColor = SlateSubtext,
                icon = GymIcons.Info,
                onClick = onEditExerciseNotes,
            )
        }
    }
}

@Composable
private fun InlineExerciseNoteCallout(
    label: String,
    text: String,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(2.dp))
            .background(SurfaceBase)
            .border(1.dp, EditorialBorder.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentColor),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
                color = accentColor,
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.bodySmall,
                color = MutedOlive,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseCard(
    detail: SessionExerciseDetail,
    unit: WeightUnit,
    hints: List<HintRow>,
    modifier: Modifier = Modifier,
    personalRecords: Set<PersonalRecordType> = emptySet(),
    editable: Boolean,
    onCommitSet: (setLogId: Long, reps: Int, kg: Double) -> Unit,
    onUncommitSet: (setLogId: Long) -> Unit,
    onDraftSet: (setLogId: Long, reps: Int?, kg: Double?, kgFromExplicitEntry: Boolean) -> Unit,
    onToggleSetSkipped: (setLogId: Long, currentlySkipped: Boolean) -> Unit,
    onSkipExercise: (skipped: Boolean) -> Unit,
    onEditExerciseNotes: () -> Unit,
    onRemoveExercise: () -> Unit,
    onOpenExerciseStats: () -> Unit,
) {
    val exercise = detail.exercise
    val sets = detail.setLogs.sortedWith(compareBy({ it.setNumber }, { it.side.ordinal }))
    val loggedSets = sets.count { it.loggedAt != null && it.reps != null && !it.isSkipped }
    val plannedSets = sets.count { !it.isSkipped }
    val incomplete = !detail.sessionExercise.isSkipped && loggedSets < plannedSets
    // Completion uses the same accent as logged set checks.
    val isComplete = !detail.sessionExercise.isSkipped &&
        plannedSets > 0 && loggedSets >= plannedSets
    val borderWidth by animateDpAsState(
        targetValue = if (isComplete) 1.5.dp else 0.dp,
        animationSpec = tween(GymMotion.Standard, easing = GymMotion.EmphasizedEasing),
        label = "exercise completion border",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isComplete) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(GymMotion.Standard, easing = GymMotion.EmphasizedEasing),
        label = "exercise completion color",
    )

    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(borderWidth, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                ExerciseNameAndBadges(
                    name = exercise.name,
                    isComplete = isComplete,
                    isFirstTime = hints.isEmpty(),
                    personalRecords = personalRecords,
                )
                Text(
                    text = buildList {
                        add(exercise.primaryMuscles.sortedTopToBottom().joinToString(" + ") { it.displayName })
                        if (exercise.isBodyweight) add("BW")
                        if (exercise.isNegativeWeight) add("Assisted")
                        add(detail.setPlanLabel())
                        if (detail.sessionExercise.isSkipped) add("Skipped")
                        else if (incomplete) add(if (loggedSets == 0) "No sets logged yet" else "Incomplete")
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = onOpenExerciseStats) {
                    Icon(GymIcons.BarChart, contentDescription = "Exercise stats")
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(GymIcons.MoreVertical, contentDescription = "Exercise options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("View stats") },
                        leadingIcon = { Icon(GymIcons.BarChart, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenExerciseStats()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (detail.sessionExercise.isSkipped) "Unskip" else "Skip exercise") },
                        leadingIcon = { Icon(GymIcons.Skip, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onSkipExercise(!detail.sessionExercise.isSkipped)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                when {
                                    detail.sessionExercise.notes.isNullOrBlank() &&
                                        detail.sessionExercise.pinnedNotes.isNullOrBlank() -> "Add notes"
                                    else -> "Edit notes"
                                },
                            )
                        },
                        leadingIcon = { Icon(GymIcons.EditNote, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEditExerciseNotes()
                        },
                    )
                    if (editable) {
                        DropdownMenuItem(
                            text = { Text("Remove from session") },
                            onClick = {
                                menuExpanded = false
                                onRemoveExercise()
                            },
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SetTableHeader()

        // The "active" set is the first one still to log; SetRow tints its index. Only while
        // editable — a finished session shown in the detail view has no current set.
        val activeSetId = if (editable) {
            sets.firstOrNull { !it.isSkipped && !(it.loggedAt != null && it.reps != null) }?.id
        } else {
            null
        }

        Column {
            sets.forEach { log ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // Each hint is already resolved per set-number (see ActiveSessionViewModel.hints),
                // so no cross-set fallback here — reusing e.g. set 1's hint for set 3 used to make
                // the "vs last time" delta compare against the wrong set, sometimes flipping its
                // sign (looked like a regression when it was really an improvement).
                val hint = hints.firstOrNull { it.setNumber == log.setNumber && it.side == log.side }
                SetRow(
                    state = SetRowState(
                        log = log,
                        targetReps = exercise.repRangeMin..exercise.repRangeMax,
                        isBodyweight = exercise.isBodyweight,
                        isNegativeWeight = exercise.isNegativeWeight,
                        unit = unit,
                        hintReps = hint?.reps,
                        hintKg = hint?.kg,
                        isActive = log.id == activeSetId,
                        showBilateralLabel = sets.any { it.side != ExerciseSide.BOTH },
                    ),
                    onCommit = { reps, kg -> onCommitSet(log.id, reps, kg) },
                    onUncommit = { onUncommitSet(log.id) },
                    onDraft = { reps, kg, kgExplicit -> onDraftSet(log.id, reps, kg, kgExplicit) },
                    onSkipToggle = { onToggleSetSkipped(log.id, log.isSkipped) },
                    editable = editable,
                )
            }
        }
    }
}

/**
 * Keeps an exercise name readable when completion and record badges appear together.
 * A [Row] with a weighted name allowed the badges to consume nearly all of the name's width,
 * causing short names such as "Lat Pullover" to wrap one character per line. A [FlowRow] keeps
 * the normal inline layout when it fits and wraps badges to a new line when it does not.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseNameAndBadges(
    name: String,
    isComplete: Boolean,
    isFirstTime: Boolean,
    personalRecords: Set<PersonalRecordType>,
) {
    var lastRecords by remember { mutableStateOf(personalRecords) }
    if (personalRecords.isNotEmpty()) lastRecords = personalRecords

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name.uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
            ),
        )
        AnimatedVisibility(
            visible = isComplete || isFirstTime,
            enter = badgeEnterTransition(),
            exit = badgeExitTransition(),
        ) {
            AnimatedContent(
                targetState = isComplete,
                transitionSpec = {
                    badgeEnterTransition()
                        .togetherWith(badgeExitTransition()) using SizeTransform(clip = false)
                },
                label = "exercise-status-badge",
            ) { complete ->
                if (complete) CompletedBadge() else FirstTimeBadge()
            }
        }
        AnimatedVisibility(
            visible = personalRecords.isNotEmpty(),
            enter = badgeEnterTransition(),
            exit = badgeExitTransition(),
        ) {
            PersonalRecordBadge(lastRecords)
        }
    }
}

private fun badgeEnterTransition() =
    fadeIn(tween(GymMotion.Standard, easing = GymMotion.EmphasizedEasing)) +
        scaleIn(
            initialScale = 0.88f,
            animationSpec = tween(GymMotion.Standard, easing = GymMotion.EmphasizedEasing),
        )

private fun badgeExitTransition() =
    fadeOut(tween(GymMotion.Quick, easing = GymMotion.ExitEasing)) +
        scaleOut(
            targetScale = 0.88f,
            animationSpec = tween(GymMotion.Quick, easing = GymMotion.ExitEasing),
        )

/**
 * Compact pill rendered next to an exercise name when there's no prior session to compare
 * against — keeps the sub-label dashes on the kg/reps chips from feeling like missing data.
 */
@Composable
private fun CompletedBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(BrandLime)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = "COMPLETED",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = DarkOnPrimary,
        )
    }
}

@Composable
private fun FirstTimeBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(SurfaceControl)
            .border(1.dp, EditorialBorder, RoundedCornerShape(2.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = "FIRST TIME",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = SlateSubtext,
        )
    }
}

@Composable
private fun PersonalRecordBadge(records: Set<PersonalRecordType>) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(BrandLime)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = records.joinToString(" · ") { it.shortLabel },
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = DarkOnPrimary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutActionsSheet(
    loggedSets: Int,
    plannedSets: Int,
    hasNotes: Boolean,
    onDismiss: () -> Unit,
    onOpenNotes: () -> Unit,
    onEndWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCard,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "WORKOUT ACTIONS",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                        ),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(BrandLime),
                        )
                        Text(
                            text = "ACTIVE SESSION · $loggedSets/$plannedSets SETS LOGGED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.0.sp,
                            ),
                            color = OliveSubtext,
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(SurfaceElevated)
                        .clickable(
                            role = Role.Button,
                            onClick = onDismiss,
                        ),
                ) {
                    Icon(
                        imageVector = GymIcons.Close,
                        contentDescription = "Close",
                        tint = SlateSubtext,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onOpenNotes)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(SurfaceControl),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = GymIcons.Notes,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WORKOUT NOTES",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "Log session energy, fatigue & notes",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = OliveSubtext,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(SurfaceControl)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (hasNotes) "SAVED" else "EMPTY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            ),
                            color = if (hasNotes) BrandLime else OliveSubtext,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BrandLime.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .clickable(onClick = onEndWorkout)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(BrandLime.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = GymIcons.Check,
                            contentDescription = null,
                            tint = BrandLime,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "END WORKOUT",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = BrandLime,
                        )
                        Text(
                            text = "Finish session and log completed sets to history",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = OliveSubtext,
                        )
                    }
                    Icon(
                        imageVector = GymIcons.ChevronForward,
                        contentDescription = null,
                        tint = BrandLime,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onDiscardWorkout)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(SurfaceControl),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = GymIcons.Delete,
                            contentDescription = null,
                            tint = DestructiveCoral,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DISCARD WORKOUT",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = DestructiveCoral,
                        )
                        Text(
                            text = "Abort session without saving set telemetry",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = OliveSubtext,
                        )
                    }
                    Icon(
                        imageVector = GymIcons.Warning,
                        contentDescription = null,
                        tint = DestructiveCoral,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesDialog(
    title: String,
    initial: String,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onCancel,
        shape = dev.francescolofranco.gymtracker.ui.theme.DialogShape,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text("Add a note") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(value) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
