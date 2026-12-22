package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapTolerance
import com.example.service.BackTapCalibrationAverager
import com.example.service.BackTapCalibrationRecorder
import com.example.service.BackTapCalibrationRejectReason
import com.example.service.BackTapDetector
import com.example.service.BackTapHaptics
import com.example.service.BackTapRecordedSample
import com.example.service.BackTapTelemetrySnapshot
import com.example.service.VeilNotificationListener
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import kotlinx.coroutines.delay

private enum class RegistrationPhase {
    SAMPLE_1,
    TRANSITION_TO_SAMPLE_2,
    SAMPLE_2,
    VERIFY_LIVE,
}

@Composable
fun BackTapCalibrationDialog(
    targetTapCount: Int,
    tolerance: BackTapTolerance,
    onSaveProfile: (BackTapCalibrationProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive

    val isTriple = targetTapCount >= 3
    val effectiveTapCount = if (isTriple) 3 else 2

    var phase by remember(effectiveTapCount) { mutableStateOf(RegistrationPhase.SAMPLE_1) }
    var sample1 by remember(effectiveTapCount) { mutableStateOf<BackTapRecordedSample?>(null) }
    var savedProfile by remember(effectiveTapCount) { mutableStateOf<BackTapCalibrationProfile?>(null) }
    var activeTapDots by remember(effectiveTapCount) { mutableIntStateOf(0) }
    var pulseTick by remember(effectiveTapCount) { mutableIntStateOf(0) }
    var retryMessage by remember(effectiveTapCount) { mutableStateOf<String?>(null) }
    var retryTick by remember(effectiveTapCount) { mutableIntStateOf(0) }
    var verifyCount by remember(effectiveTapCount) { mutableIntStateOf(0) }
    var verifyLit by remember(effectiveTapCount) { mutableStateOf(false) }
    var telemetry by remember(effectiveTapCount) {
        mutableStateOf(BackTapTelemetrySnapshot.empty())
    }

    // Pre-resolved retry messages so callbacks don't need Compose context
    val msgIncompleteSingle = stringResource(R.string.back_tap_register_retry_incomplete_single, effectiveTapCount)
    val msgIncompletePlural = stringResource(R.string.back_tap_register_retry_incomplete_multi, effectiveTapCount)
    val msgTooMany = stringResource(R.string.back_tap_register_retry_too_many, effectiveTapCount)
    val msgShaking = stringResource(R.string.back_tap_register_retry_shaking)
    val msgSideBump = stringResource(R.string.back_tap_register_retry_side_bump)
    val msgUneven = stringResource(R.string.back_tap_register_retry_uneven)
    val msgInconsistent = stringResource(R.string.back_tap_register_retry_inconsistent)

    // Suspend background back-tap actions while registration/verification modal is open
    DisposableEffect(Unit) {
        VeilNotificationListener.setBackTapCalibrationActive(true)
        onDispose {
            VeilNotificationListener.setBackTapCalibrationActive(false)
        }
    }

    val latestOnSaveProfile = androidx.compose.runtime.rememberUpdatedState(onSaveProfile)

    // Recording engine for Samples 1 & 2
    val recorder = remember(context, effectiveTapCount) {
        BackTapCalibrationRecorder(
            context = context,
            targetTapCount = effectiveTapCount,
            onTapSpikeDetected = { tapIndex, _ ->
                BackTapHaptics.triggerCalibrationPing(context)
                activeTapDots = tapIndex.coerceIn(0, effectiveTapCount)
                retryMessage = null
                pulseTick += 1
            },
            onSampleCaptured = { captured ->
                BackTapHaptics.triggerActionPulse(context)
                retryMessage = null
                activeTapDots = effectiveTapCount
                pulseTick += 1
                if (phase == RegistrationPhase.SAMPLE_1) {
                    sample1 = captured
                    phase = RegistrationPhase.TRANSITION_TO_SAMPLE_2
                } else if (phase == RegistrationPhase.SAMPLE_2) {
                    val first = sample1
                    if (first != null) {
                        val averaged = BackTapCalibrationAverager.averageSamples(
                            targetTapCount = effectiveTapCount,
                            sample1 = first,
                            sample2 = captured,
                        )
                        savedProfile = averaged
                        latestOnSaveProfile.value(averaged)
                        phase = RegistrationPhase.VERIFY_LIVE
                    } else {
                        sample1 = captured
                        phase = RegistrationPhase.TRANSITION_TO_SAMPLE_2
                    }
                }
            },
            onSampleRejected = { reason, detectedTaps ->
                activeTapDots = 0
                retryMessage = when (reason) {
                    BackTapCalibrationRejectReason.INCOMPLETE_TAPS -> {
                        if (detectedTaps <= 1) msgIncompleteSingle else msgIncompletePlural
                    }
                    BackTapCalibrationRejectReason.TOO_MANY_TAPS -> msgTooMany
                    BackTapCalibrationRejectReason.MOVEMENT_OR_SHAKING -> msgShaking
                    BackTapCalibrationRejectReason.SIDE_BUMP -> msgSideBump
                    BackTapCalibrationRejectReason.UNEVEN_OR_SLOW_RHYTHM -> msgUneven
                    BackTapCalibrationRejectReason.INCONSISTENT_WITH_FIRST_SAMPLE -> msgInconsistent
                }
                retryTick += 1
            },
        )
    }

    // Live confirmation detector used exclusively in VERIFY_LIVE step
    val verifyDetector = remember(context, effectiveTapCount) {
        BackTapDetector(
            context = context,
            initialDoubleProfile = null,
            initialTripleProfile = null,
            initialTolerance = tolerance,
            initialWaitForTripleTap = isTriple,
            onDoubleTap = {
                if (!isTriple) {
                    BackTapHaptics.triggerActionPulse(context)
                    verifyCount += 1
                    pulseTick += 1
                }
            },
            onTripleTap = {
                if (isTriple) {
                    BackTapHaptics.triggerActionPulse(context)
                    verifyCount += 1
                    pulseTick += 1
                }
            },
        )
    }

    // Keep live verification detector synced with saved profile + tolerance
    LaunchedEffect(savedProfile, tolerance, isTriple) {
        val profile = savedProfile
        if (isTriple) {
            verifyDetector.tripleTapProfile = profile
            verifyDetector.doubleTapProfile = null
        } else {
            verifyDetector.doubleTapProfile = profile
            verifyDetector.tripleTapProfile = null
        }
        verifyDetector.tolerance = tolerance
        verifyDetector.waitForTripleTap = isTriple
    }

    // Lifecycle management between recording phases and verification phase
    DisposableEffect(phase, recorder, verifyDetector) {
        when (phase) {
            RegistrationPhase.SAMPLE_1 -> {
                verifyDetector.stop()
                recorder.start(referenceSample = null)
            }
            RegistrationPhase.TRANSITION_TO_SAMPLE_2 -> {
                verifyDetector.stop()
                recorder.pauseCapture()
            }
            RegistrationPhase.SAMPLE_2 -> {
                verifyDetector.stop()
                recorder.resumeCapture(referenceSample = sample1)
            }
            RegistrationPhase.VERIFY_LIVE -> {
                recorder.stop()
                val profile = savedProfile
                if (isTriple) {
                    verifyDetector.tripleTapProfile = profile
                    verifyDetector.doubleTapProfile = null
                } else {
                    verifyDetector.doubleTapProfile = profile
                    verifyDetector.tripleTapProfile = null
                }
                verifyDetector.tolerance = tolerance
                verifyDetector.waitForTripleTap = isTriple
                verifyDetector.start()
            }
        }
        onDispose { }
    }

    DisposableEffect(recorder, verifyDetector) {
        onDispose {
            recorder.stop()
            verifyDetector.stop()
        }
    }

    // Poll per-sensor telemetry at ~30 fps for live sparklines and frozen window inspection
    LaunchedEffect(recorder, phase) {
        telemetry = recorder.snapshotTelemetry()
        while (phase != RegistrationPhase.VERIFY_LIVE) {
            delay(33L)
            telemetry = recorder.snapshotTelemetry()
        }
    }

    // Auto-advance from Sample 1 confirmation pause -> Sample 2 capture
    LaunchedEffect(phase) {
        if (phase == RegistrationPhase.TRANSITION_TO_SAMPLE_2) {
            delay(1150L)
            activeTapDots = 0
            phase = RegistrationPhase.SAMPLE_2
        }
    }

    // Auto-clear retry banner after a few seconds
    LaunchedEffect(retryTick) {
        if (retryTick > 0) {
            delay(3200L)
            retryMessage = null
        }
    }

    // Flash confirmation highlight when a live verification tap fires
    LaunchedEffect(verifyCount) {
        if (verifyCount > 0) {
            verifyLit = true
            delay(1000L)
            verifyLit = false
        }
    }

    // Pulse ripple animation on every detected tap or verification event
    val rippleProgress = remember { Animatable(1f) }
    LaunchedEffect(pulseTick) {
        if (pulseTick > 0) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            )
        }
    }

    val successGreen = Color(0xFF4ADE80)
    val warningAmber = Color(0xFFF59E0B)

    val progressFraction by animateFloatAsState(
        targetValue = when (phase) {
            RegistrationPhase.SAMPLE_1 -> 0.16f + (activeTapDots.toFloat() / effectiveTapCount) * 0.30f
            RegistrationPhase.TRANSITION_TO_SAMPLE_2 -> 0.50f
            RegistrationPhase.SAMPLE_2 -> 0.52f + (activeTapDots.toFloat() / effectiveTapCount) * 0.44f
            RegistrationPhase.VERIFY_LIVE -> 1.0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "calibration_ring_progress",
    )

    val ringColor by animateColorAsState(
        targetValue = when {
            phase == RegistrationPhase.VERIFY_LIVE && (verifyLit || verifyCount > 0) -> successGreen
            phase == RegistrationPhase.TRANSITION_TO_SAMPLE_2 -> successGreen
            retryMessage != null -> warningAmber
            else -> accentColor
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "calibration_ring_color",
    )

    val sensorAvailable = recorder.isSensorAvailable
    val stepIndex = when (phase) {
        RegistrationPhase.SAMPLE_1 -> 0
        RegistrationPhase.TRANSITION_TO_SAMPLE_2, RegistrationPhase.SAMPLE_2 -> 1
        RegistrationPhase.VERIFY_LIVE -> 2
    }

    val resetRegistration = {
        recorder.resetSessionPeaks()
        sample1 = null
        savedProfile = null
        activeTapDots = 0
        retryMessage = null
        verifyCount = 0
        verifyLit = false
        phase = RegistrationPhase.SAMPLE_1
        telemetry = recorder.snapshotTelemetry()
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isTriple) "back_tap_register_triple_dialog" else "back_tap_register_double_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        val trackColor = contentColor.copy(alpha = 0.12f)

        // Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (isTriple) {
                            R.string.back_tap_register_triple_title
                        } else {
                            R.string.back_tap_register_double_title
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when (phase) {
                        RegistrationPhase.SAMPLE_1 -> stringResource(R.string.back_tap_register_step_1_badge)
                        RegistrationPhase.TRANSITION_TO_SAMPLE_2,
                        RegistrationPhase.SAMPLE_2 -> stringResource(R.string.back_tap_register_step_2_badge)
                        RegistrationPhase.VERIFY_LIVE -> stringResource(R.string.back_tap_register_step_verify_badge)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = ringColor,
                    modifier = Modifier.testTag("back_tap_register_step_badge"),
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("back_tap_register_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.back_tap_register_close_cd),
                    tint = mutedColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3-Segment Progress Indicator (Sample 1 / Sample 2 / Verify)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            repeat(3) { idx ->
                val filled = idx <= stepIndex
                val segmentColor by animateColorAsState(
                    targetValue = when {
                        idx < stepIndex || (idx == 2 && verifyCount > 0) -> successGreen
                        filled -> accentColor
                        else -> trackColor
                    },
                    label = "step_seg_$idx",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(segmentColor),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            // Compact Enrollment Ring Visual
            val ringCd = stringResource(R.string.cd_back_tap_register_ring)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .semantics { contentDescription = ringCd },
            ) {
                Canvas(modifier = Modifier.size(100.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = size.minDimension / 2f - 8.dp.toPx()

                // Expanding pulse ripple on tap detection
                if (rippleProgress.value < 1f) {
                    val rippleAlpha = (1f - rippleProgress.value) * 0.45f
                    val rippleRadius = outerRadius * (0.72f + rippleProgress.value * 0.34f)
                    drawCircle(
                        color = ringColor.copy(alpha = rippleAlpha),
                        radius = rippleRadius,
                        center = center,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }

                // Subtle inner orbital fill
                drawCircle(
                    color = ringColor.copy(alpha = 0.08f),
                    radius = outerRadius - 10.dp.toPx(),
                    center = center,
                )

                // Background ring track
                drawCircle(
                    color = trackColor,
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = 6.dp.toPx()),
                )

                // Animated enrollment progress arc
                val arcDiameter = outerRadius * 2f
                val arcTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progressFraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Center Icon
            val iconScale by animateFloatAsState(
                targetValue = if (verifyLit || phase == RegistrationPhase.TRANSITION_TO_SAMPLE_2) 1.14f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "register_icon_scale",
            )
            Icon(
                imageVector = if (phase == RegistrationPhase.VERIFY_LIVE && verifyCount > 0 ||
                    phase == RegistrationPhase.TRANSITION_TO_SAMPLE_2
                ) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Outlined.TouchApp
                },
                contentDescription = null,
                tint = ringColor,
                modifier = Modifier
                    .size(34.dp)
                    .scale(iconScale),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tap Cadence Dots (during Sample 1 & Sample 2) or Verification Status
        if (phase != RegistrationPhase.VERIFY_LIVE) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("back_tap_register_tap_dots"),
            ) {
                repeat(effectiveTapCount) { index ->
                    val lit = index < activeTapDots
                    val dotScale by animateFloatAsState(
                        targetValue = if (lit) 1.25f else 1.0f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "tap_dot_scale_$index",
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (lit) {
                            if (phase == RegistrationPhase.TRANSITION_TO_SAMPLE_2) successGreen else accentColor
                        } else {
                            trackColor
                        },
                        label = "tap_dot_color_$index",
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .scale(dotScale)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Primary Instruction / Status Prompt
        AnimatedContent(
            targetState = Triple(phase, retryMessage, verifyCount),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
            label = "calibration_prompt_transition",
        ) { (currentPhase, currentRetry, currentVerifyCount) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val headlineText = when {
                    !sensorAvailable -> stringResource(R.string.settings_back_tap_test_sensor_unavailable)
                    currentPhase == RegistrationPhase.SAMPLE_1 -> stringResource(
                        if (isTriple) {
                            R.string.back_tap_register_prompt_triple_1
                        } else {
                            R.string.back_tap_register_prompt_double_1
                        },
                    )
                    currentPhase == RegistrationPhase.TRANSITION_TO_SAMPLE_2 ->
                        stringResource(R.string.back_tap_register_sample_1_saved)
                    currentPhase == RegistrationPhase.SAMPLE_2 -> stringResource(
                        if (isTriple) {
                            R.string.back_tap_register_prompt_triple_2
                        } else {
                            R.string.back_tap_register_prompt_double_2
                        },
                    )
                    currentVerifyCount > 0 -> stringResource(
                        if (isTriple) {
                            R.string.back_tap_register_verify_triple_success
                        } else {
                            R.string.back_tap_register_verify_double_success
                        },
                        currentVerifyCount,
                    )
                    else -> stringResource(
                        if (isTriple) {
                            R.string.back_tap_register_verify_triple_prompt
                        } else {
                            R.string.back_tap_register_verify_double_prompt
                        },
                    )
                }

                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = when {
                        !sensorAvailable -> mutedColor
                        currentPhase == RegistrationPhase.VERIFY_LIVE && currentVerifyCount > 0 -> successGreen
                        currentPhase == RegistrationPhase.TRANSITION_TO_SAMPLE_2 -> successGreen
                        else -> contentColor
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("back_tap_register_prompt"),
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (currentRetry != null && currentPhase != RegistrationPhase.VERIFY_LIVE) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = warningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, warningAmber.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("back_tap_register_retry_banner"),
                    ) {
                        Text(
                            text = currentRetry,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = warningAmber,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                } else if (currentPhase != RegistrationPhase.VERIFY_LIVE && sensorAvailable) {
                    Text(
                        text = stringResource(R.string.back_tap_register_hold_steady_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Per-Sensor Live / Frozen Waveform Lanes
        Spacer(modifier = Modifier.height(12.dp))
        BackTapWaveformPanel(
            telemetry = telemetry,
            modifier = Modifier.fillMaxWidth(),
        )

        // Calibrated Signature Summary Card on Final Verification Step
        val completedProfile = savedProfile
        if (phase == RegistrationPhase.VERIFY_LIVE && completedProfile != null) {
            Spacer(modifier = Modifier.height(12.dp))
            VeilCard(
                tier = VeilSurfaceTier.SUBTLE,
                shape = RoundedCornerShape(14.dp),
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("back_tap_register_summary_card"),
            ) {
                val cardContent = LocalContentColor.current
                val cardMuted = cardContent.copy(alpha = 0.72f)
                val toleranceLabel = stringResource(
                    when (tolerance) {
                        BackTapTolerance.STRICT -> R.string.settings_back_tap_tolerance_strict
                        BackTapTolerance.BALANCED -> R.string.settings_back_tap_tolerance_balanced
                        BackTapTolerance.RELAXED -> R.string.settings_back_tap_tolerance_relaxed
                    },
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.back_tap_register_metric_peak),
                            style = MaterialTheme.typography.labelSmall,
                            color = cardMuted,
                        )
                        Text(
                            text = stringResource(
                                R.string.back_tap_register_metric_peak_value,
                                completedProfile.avgPeakMps2,
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = cardContent,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.back_tap_register_metric_rhythm),
                            style = MaterialTheme.typography.labelSmall,
                            color = cardMuted,
                        )
                        Text(
                            text = stringResource(
                                R.string.back_tap_register_metric_rhythm_value,
                                completedProfile.avgIntervalMs.toInt(),
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = cardContent,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.settings_back_tap_tolerance_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = cardMuted,
                        )
                        Text(
                            text = toleranceLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                        )
                    }
                }
            }
        }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bottom Action Controls
        if (phase == RegistrationPhase.VERIFY_LIVE) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                VeilPillButton(
                    onClick = resetRegistration,
                    selected = false,
                    tier = VeilSurfaceTier.SUBTLE,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("back_tap_register_reregister_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.back_tap_register_reregister),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                    }
                }
                VeilPillButton(
                    onClick = onDismiss,
                    selected = true,
                    tier = VeilSurfaceTier.ELEVATED,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("back_tap_register_done_button"),
                ) {
                    Text(
                        text = stringResource(R.string.back_tap_register_done),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                }
            }
        } else {
            VeilPillButton(
                onClick = onDismiss,
                selected = false,
                tier = VeilSurfaceTier.SUBTLE,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("back_tap_register_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.back_tap_register_cancel),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}
