package dev.francescolofranco.gymtracker.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.francescolofranco.gymtracker.R
import dev.francescolofranco.gymtracker.domain.OnboardingStep
import dev.francescolofranco.gymtracker.domain.WeightUnit
import dev.francescolofranco.gymtracker.ui.components.AppLogo
import dev.francescolofranco.gymtracker.ui.components.GymIcons
import dev.francescolofranco.gymtracker.ui.components.LogoVariant
import dev.francescolofranco.gymtracker.ui.components.NumpadSheet
import dev.francescolofranco.gymtracker.ui.motion.GymMotion
import dev.francescolofranco.gymtracker.ui.screens.sessions.convertFromKg
import dev.francescolofranco.gymtracker.ui.screens.sessions.convertToKg
import dev.francescolofranco.gymtracker.ui.screens.sessions.formatWeightNumber
import dev.francescolofranco.gymtracker.ui.screens.sessions.label
import dev.francescolofranco.gymtracker.ui.theme.BrandLime
import dev.francescolofranco.gymtracker.ui.theme.DarkOnPrimary
import dev.francescolofranco.gymtracker.ui.theme.DarkOnSurface
import dev.francescolofranco.gymtracker.ui.theme.EditorialBorder
import dev.francescolofranco.gymtracker.ui.theme.MutedOlive
import dev.francescolofranco.gymtracker.ui.theme.OliveSubtext
import dev.francescolofranco.gymtracker.ui.theme.OswaldFontFamily
import dev.francescolofranco.gymtracker.ui.theme.SlateSubtext
import dev.francescolofranco.gymtracker.ui.theme.SpaceGroteskFontFamily
import dev.francescolofranco.gymtracker.ui.theme.SubtleBorder
import dev.francescolofranco.gymtracker.ui.theme.SurfaceCard
import dev.francescolofranco.gymtracker.ui.theme.SurfaceControl
import dev.francescolofranco.gymtracker.ui.theme.SurfaceDeep
import kotlinx.coroutines.launch

@Composable
fun OnboardingWizardScreen(
    unit: WeightUnit,
    bodyWeightKg: Double?,
    weeklyGoal: Int,
    isReplay: Boolean,
    onUnitChange: (WeightUnit) -> Unit,
    onBodyWeightChange: (Double?) -> Unit,
    onWeeklyGoalChange: (Int) -> Unit,
    onStartFirstWorkout: () -> Unit,
    onOpenTemplates: () -> Unit,
    onDismiss: () -> Unit,
) {
    val steps = OnboardingStep.entries
    val pagerState = rememberPagerState(pageCount = { steps.size })
    val scope = rememberCoroutineScope()

    val context = LocalContext.current
    var pendingStart by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        pendingStart?.invoke()
        pendingStart = null
    }
    fun startWithPermission(start: () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            start()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            start()
        } else {
            pendingStart = start
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        } else {
            onDismiss()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDeep)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        WizardTopHeader(
            currentStepIndex = pagerState.currentPage,
            totalSteps = steps.size,
            isReplay = isReplay,
            onDismiss = onDismiss,
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            when (steps[page]) {
                OnboardingStep.WELCOME -> WelcomeStep()
                OnboardingStep.SETUP -> SetupStep(
                    unit = unit,
                    bodyWeightKg = bodyWeightKg,
                    weeklyGoal = weeklyGoal,
                    onUnitChange = onUnitChange,
                    onBodyWeightChange = onBodyWeightChange,
                    onWeeklyGoalChange = onWeeklyGoalChange,
                )
                OnboardingStep.LOGGING -> LoggingStep()
                OnboardingStep.FIRST_WORKOUT -> FirstWorkoutStep(
                    isReplay = isReplay,
                    onStartFirstWorkout = { startWithPermission(onStartFirstWorkout) },
                    onOpenTemplates = onOpenTemplates,
                    onDismiss = onDismiss,
                )
            }
        }

        if (pagerState.currentPage < steps.lastIndex) {
            WizardBottomFooter(
                canGoBack = pagerState.currentPage > 0,
                onBack = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                },
                onNext = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
            )
        } else {
            // Keep a minimal Back link on the final step so users can revisit setup without swiping.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Start,
            ) {
                TextButton(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    },
                ) {
                    Icon(
                        imageVector = GymIcons.ArrowBack,
                        contentDescription = null,
                        tint = OliveSubtext,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.onboarding_back),
                        style = MaterialTheme.typography.labelLarge,
                        color = OliveSubtext,
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardTopHeader(
    currentStepIndex: Int,
    totalSteps: Int,
    isReplay: Boolean,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(totalSteps) { index ->
                val color by animateColorAsState(
                    targetValue = if (index <= currentStepIndex) BrandLime else SurfaceControl,
                    animationSpec = tween(GymMotion.Standard),
                    label = "stepBarColor",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.onboarding_step_indicator, currentStepIndex + 1, totalSteps),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                color = OliveSubtext,
            )
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(if (isReplay) R.string.onboarding_close else R.string.onboarding_skip),
                    style = MaterialTheme.typography.labelLarge,
                    color = MutedOlive,
                )
            }
        }
    }
}

@Composable
private fun WizardBottomFooter(
    canGoBack: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canGoBack) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(2.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, EditorialBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_back),
                    style = MaterialTheme.typography.labelLarge,
                    color = DarkOnSurface,
                )
            }
        }
        Button(
            onClick = onNext,
            shape = RoundedCornerShape(2.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandLime,
                contentColor = DarkOnPrimary,
            ),
            modifier = Modifier
                .weight(if (canGoBack) 2f else 1f)
                .height(50.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_next),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OswaldFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = GymIcons.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun StepHeadline(
    title: String,
    subtitle: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontFamily = OswaldFontFamily,
                fontWeight = FontWeight.Bold,
                lineHeight = 36.sp,
            ),
            color = DarkOnSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SpaceGroteskFontFamily),
            color = SlateSubtext,
        )
    }
}

@Composable
private fun EditorialInfoCard(
    icon: ImageVector,
    title: String,
    body: String,
    iconTint: androidx.compose.ui.graphics.Color = BrandLime,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(SurfaceCard)
            .border(1.dp, SubtleBorder, RoundedCornerShape(4.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceControl),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                color = DarkOnSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateSubtext,
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppLogo(
            size = 48.dp,
            variant = LogoVariant.FullLockup,
            showContainer = true,
        )

        StepHeadline(
            title = stringResource(R.string.onboarding_welcome_title),
            subtitle = stringResource(R.string.onboarding_welcome_subtitle),
        )

        EditorialInfoCard(
            icon = GymIcons.CloudDone,
            title = stringResource(R.string.onboarding_welcome_offline_title),
            body = stringResource(R.string.onboarding_welcome_offline_body),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceCard)
                .border(1.dp, SubtleBorder, RoundedCornerShape(4.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_welcome_tabs_title),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                color = DarkOnSurface,
            )
            TabSummaryRow(
                icon = GymIcons.Calendar,
                name = stringResource(R.string.tab_sessions),
                description = "Start workouts, resume active lifts, and review history.",
            )
            TabSummaryRow(
                icon = GymIcons.Dumbbell,
                name = stringResource(R.string.tab_exercises),
                description = "Browse muscles, create movements, and inspect PRs.",
            )
            TabSummaryRow(
                icon = GymIcons.BarChart,
                name = stringResource(R.string.tab_stats),
                description = "Track weekly muscle coverage and training volume.",
            )
            TabSummaryRow(
                icon = GymIcons.Settings,
                name = stringResource(R.string.tab_settings),
                description = "Configure units, templates, timer, and backups.",
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceControl)
                .border(1.dp, EditorialBorder, RoundedCornerShape(4.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = GymIcons.Restore,
                contentDescription = null,
                tint = BrandLime,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.onboarding_welcome_restore_note),
                style = MaterialTheme.typography.bodySmall,
                color = OliveSubtext,
            )
        }
    }
}

@Composable
private fun TabSummaryRow(
    icon: ImageVector,
    name: String,
    description: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = BrandLime,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "$name — ",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = DarkOnSurface,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = SlateSubtext,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SetupStep(
    unit: WeightUnit,
    bodyWeightKg: Double?,
    weeklyGoal: Int,
    onUnitChange: (WeightUnit) -> Unit,
    onBodyWeightChange: (Double?) -> Unit,
    onWeeklyGoalChange: (Int) -> Unit,
) {
    var showBodyWeightNumpad by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        StepHeadline(
            title = stringResource(R.string.onboarding_setup_title),
            subtitle = stringResource(R.string.onboarding_setup_subtitle),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceCard)
                .border(1.dp, SubtleBorder, RoundedCornerShape(4.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_setup_unit_label),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                color = OliveSubtext,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WeightUnit.entries.forEach { candidate ->
                    val selected = candidate == unit
                    val label = if (candidate == WeightUnit.KG) "KG (Kilograms)" else "LB (Pounds)"
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) BrandLime else SurfaceControl)
                            .border(
                                width = 1.dp,
                                color = if (selected) BrandLime else EditorialBorder,
                                shape = RoundedCornerShape(4.dp),
                            )
                            .clickable { onUnitChange(candidate) },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) DarkOnPrimary else DarkOnSurface,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceCard)
                .border(1.dp, SubtleBorder, RoundedCornerShape(4.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_setup_bodyweight_label),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                color = OliveSubtext,
            )
            val displayWeight = bodyWeightKg?.let {
                "${formatWeightNumber(convertFromKg(it, unit))} ${unit.label()}"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(SurfaceControl)
                    .border(1.dp, EditorialBorder, RoundedCornerShape(4.dp))
                    .clickable { showBodyWeightNumpad = true }
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = displayWeight ?: stringResource(R.string.onboarding_setup_bodyweight_not_set),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (displayWeight != null) DarkOnSurface else MutedOlive,
                )
                Text(
                    text = stringResource(
                        if (displayWeight != null) {
                            R.string.onboarding_setup_bodyweight_edit
                        } else {
                            R.string.onboarding_setup_bodyweight_tap
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                    color = BrandLime,
                )
            }
            Text(
                text = stringResource(R.string.onboarding_setup_bodyweight_helper),
                style = MaterialTheme.typography.bodySmall,
                color = SlateSubtext,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceCard)
                .border(1.dp, SubtleBorder, RoundedCornerShape(4.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_setup_goal_label),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                    color = OliveSubtext,
                )
                Text(
                    text = "$weeklyGoal session${if (weeklyGoal == 1) "" else "s"} / week",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandLime,
                )
            }
            Text(
                text = stringResource(R.string.onboarding_setup_goal_helper),
                style = MaterialTheme.typography.bodySmall,
                color = SlateSubtext,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (1..7).forEach { goal ->
                    val selected = goal == weeklyGoal
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) BrandLime else SurfaceControl)
                            .border(
                                width = 1.dp,
                                color = if (selected) BrandLime else EditorialBorder,
                                shape = RoundedCornerShape(4.dp),
                            )
                            .clickable { onWeeklyGoalChange(goal) },
                    ) {
                        Text(
                            text = goal.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) DarkOnPrimary else DarkOnSurface,
                        )
                    }
                }
            }
        }
    }

    if (showBodyWeightNumpad) {
        val initialDisplay = bodyWeightKg?.let { convertFromKg(it, unit) } ?: 0.0
        var draftValue by remember(showBodyWeightNumpad, initialDisplay) { mutableStateOf(initialDisplay) }
        var edited by remember(showBodyWeightNumpad) { mutableStateOf(false) }
        NumpadSheet(
            initialValue = initialDisplay,
            allowDecimal = true,
            allowNegative = false,
            minValue = 0.0,
            maxValue = if (unit == WeightUnit.KG) 500.0 else 1100.0,
            label = "Bodyweight",
            unitLabel = unit.label(),
            onValueChange = { v ->
                if (v != initialDisplay || edited) {
                    draftValue = v
                    edited = true
                }
            },
            onDismiss = {
                if (edited) {
                    val kg = if (draftValue <= 0.0) null else convertToKg(draftValue, unit)
                    onBodyWeightChange(kg)
                }
                showBodyWeightNumpad = false
            },
        )
    }
}

@Composable
private fun LoggingStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StepHeadline(
            title = stringResource(R.string.onboarding_logging_title),
            subtitle = stringResource(R.string.onboarding_logging_subtitle),
        )
        Spacer(Modifier.height(4.dp))
        EditorialInfoCard(
            icon = GymIcons.Edit,
            title = stringResource(R.string.onboarding_logging_weight_title),
            body = stringResource(R.string.onboarding_logging_weight_body),
        )
        EditorialInfoCard(
            icon = GymIcons.SwapVertical,
            title = stringResource(R.string.onboarding_logging_reps_title),
            body = stringResource(R.string.onboarding_logging_reps_body),
        )
        EditorialInfoCard(
            icon = GymIcons.Check,
            title = stringResource(R.string.onboarding_logging_complete_title),
            body = stringResource(R.string.onboarding_logging_complete_body),
        )
        EditorialInfoCard(
            icon = GymIcons.Timer,
            title = stringResource(R.string.onboarding_logging_notes_title),
            body = stringResource(R.string.onboarding_logging_notes_body),
        )
    }
}

@Composable
private fun FirstWorkoutStep(
    isReplay: Boolean,
    onStartFirstWorkout: () -> Unit,
    onOpenTemplates: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StepHeadline(
            title = stringResource(R.string.onboarding_first_title),
            subtitle = stringResource(R.string.onboarding_first_subtitle),
        )

        EditorialInfoCard(
            icon = GymIcons.Add,
            title = stringResource(R.string.onboarding_first_blank_title),
            body = stringResource(R.string.onboarding_first_blank_body),
        )

        EditorialInfoCard(
            icon = GymIcons.Bookmark,
            title = stringResource(R.string.onboarding_first_template_title),
            body = stringResource(R.string.onboarding_first_template_body),
        )

        Spacer(Modifier.height(8.dp))

        if (isReplay) {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(2.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandLime,
                    contentColor = DarkOnPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_done),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = OswaldFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                    ),
                )
            }
        } else {
            Button(
                onClick = onStartFirstWorkout,
                shape = RoundedCornerShape(2.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandLime,
                    contentColor = DarkOnPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Icon(
                    imageVector = GymIcons.Play,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.onboarding_first_cta_start),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = OswaldFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                    ),
                )
            }

            OutlinedButton(
                onClick = onOpenTemplates,
                shape = RoundedCornerShape(2.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, EditorialBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SurfaceCard,
                    contentColor = DarkOnSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(
                    imageVector = GymIcons.Bookmark,
                    contentDescription = null,
                    tint = BrandLime,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.onboarding_first_cta_template),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                )
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_first_cta_explore),
                    style = MaterialTheme.typography.labelLarge,
                    color = OliveSubtext,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
