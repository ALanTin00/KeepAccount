package com.example.keepaccount.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.keepaccount.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val ROCKET_ANIMATION_DURATION_MILLIS = 3_400
private const val IGNITION_START = 0.055f
private const val LIFT_OFF_START = 0.155f
private const val ROCKET_EXIT = 0.70f
private const val SUCCESS_START = 0.73f

@Composable
internal fun RocketLaunchOverlay(
    trigger: Int,
    onFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember(trigger) { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val scene = remember(trigger) { createRocketScene(trigger) }

    LaunchedEffect(trigger) {
        launch {
            delay(180)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(250)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(190)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(1_860)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = ROCKET_ANIMATION_DURATION_MILLIS,
                easing = LinearEasing,
            ),
        )
        onFinished(trigger)
    }

    val currentProgress = progress.value
    val successProgress = smoothStep(SUCCESS_START, 0.84f, currentProgress)
    val successFade = 1f - smoothStep(0.93f, 1f, currentProgress)
    val celebrationProgress =
        ((currentProgress - SUCCESS_START) / (1f - SUCCESS_START)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(trigger) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRocketScene(
                progress = currentProgress,
                scene = scene,
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(210.dp)
                .graphicsLayer {
                    alpha = successProgress * successFade
                    val scale = 0.78f + successProgress * 0.22f
                    scaleX = scale
                    scaleY = scale
                    translationY = size.height * -0.08f
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawSuccessBurst(
                    progress = celebrationProgress,
                    fade = successFade,
                )
            }
            Text(
                text = stringResource(R.string.rocket_launch_success),
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val pulse = sin(celebrationProgress * PI.toFloat() * 7f)
                            .coerceAtLeast(0f) * 0.045f * successFade
                        scaleX = 1f + pulse
                        scaleY = 1f + pulse
                    },
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium.copy(
                    letterSpacing = 0.sp,
                    shadow = Shadow(
                        color = Color(0xFFFFD166),
                        offset = Offset.Zero,
                        blurRadius = 18f,
                    ),
                ),
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

private fun DrawScope.drawSuccessBurst(
    progress: Float,
    fade: Float,
) {
    if (progress <= 0f || fade <= 0f) return

    val center = this.center
    val minimumDimension = size.minDimension
    val entrance = smoothStep(0f, 0.20f, progress)
    val energyPulse = 0.86f + sin(progress * PI.toFloat() * 8f) * 0.14f
    val colors = listOf(
        Color(0xFFFFD166),
        Color(0xFFFF8C42),
        Color(0xFF72D39B),
        Color.White,
    )

    drawCircle(
        color = Color(0xFFFFD166).copy(alpha = entrance * fade * 0.10f),
        radius = minimumDimension * 0.28f * energyPulse,
        center = center,
    )

    repeat(28) { index ->
        val angle = index * (2f * PI.toFloat() / 28f) + progress * 0.34f
        val direction = Offset(cos(angle), sin(angle))
        val alternatingLength = if (index % 2 == 0) 0.12f else 0.075f
        val innerRadius = minimumDimension * (0.22f + 0.014f * sin(progress * 19f + index))
        val outerRadius = innerRadius + minimumDimension * alternatingLength * entrance * energyPulse
        drawLine(
            color = colors[index % colors.size].copy(
                alpha = fade * entrance * if (index % 2 == 0) 0.78f else 0.48f,
            ),
            start = center + direction * innerRadius,
            end = center + direction * outerRadius,
            strokeWidth = minimumDimension * if (index % 2 == 0) 0.010f else 0.006f,
            cap = StrokeCap.Round,
        )
    }

    repeat(3) { index ->
        val delay = index * 0.11f
        if (progress <= delay) return@repeat
        val localProgress = ((progress - delay) / 0.60f).coerceIn(0f, 1f)
        val ringAlpha = (1f - localProgress).pow(1.7f) * fade
        drawCircle(
            color = colors[index].copy(alpha = ringAlpha * 0.85f),
            radius = minimumDimension * (0.17f + localProgress * 0.35f),
            center = center,
            style = Stroke(
                width = minimumDimension * (0.014f - localProgress * 0.009f),
            ),
        )
    }

    repeat(24) { index ->
        val delay = (index % 6) * 0.025f
        if (progress <= delay) return@repeat
        val localProgress = ((progress - delay) / 0.82f).coerceIn(0f, 1f)
        val angle = index * (2f * PI.toFloat() / 24f) + index % 3 * 0.12f
        val direction = Offset(cos(angle), sin(angle))
        val distance = minimumDimension * (0.16f + localProgress * (0.30f + index % 4 * 0.018f))
        val spark = center + direction * distance
        val sparkAlpha = (1f - localProgress).pow(1.35f) * fade
        val tailLength = minimumDimension * 0.055f * (1f - localProgress)

        drawLine(
            color = colors[index % colors.size].copy(alpha = sparkAlpha * 0.72f),
            start = spark - direction * tailLength,
            end = spark,
            strokeWidth = minimumDimension * 0.009f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = colors[index % colors.size].copy(alpha = sparkAlpha),
            radius = minimumDimension * (0.006f + index % 3 * 0.0015f),
            center = spark,
        )
    }

    val flareLength = minimumDimension * 0.19f * entrance
    drawLine(
        color = Color.White.copy(alpha = fade * entrance * 0.82f),
        start = Offset(center.x - minimumDimension * 0.20f, center.y),
        end = Offset(center.x - minimumDimension * 0.20f - flareLength, center.y),
        strokeWidth = minimumDimension * 0.008f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.White.copy(alpha = fade * entrance * 0.82f),
        start = Offset(center.x + minimumDimension * 0.20f, center.y),
        end = Offset(center.x + minimumDimension * 0.20f + flareLength, center.y),
        strokeWidth = minimumDimension * 0.008f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawRocketScene(
    progress: Float,
    scene: RocketScene,
) {
    val minimumDimension = size.minDimension
    val nightEnter = smoothStep(0f, 0.16f, progress)
    val nightExit = 1f - smoothStep(0.86f, 1f, progress)
    val nightAlpha = nightEnter * nightExit

    drawRect(Color(0xFF07141D).copy(alpha = nightAlpha * 0.82f))
    drawStars(scene.stars, nightAlpha, minimumDimension)

    val shakeStrength = when {
        progress < IGNITION_START -> 0f
        progress < LIFT_OFF_START -> {
            smoothStep(IGNITION_START, 0.09f, progress) *
                (1f - smoothStep(0.12f, LIFT_OFF_START, progress))
        }
        progress < 0.24f -> 1f - smoothStep(LIFT_OFF_START, 0.24f, progress)
        else -> 0f
    }
    val shakeX = sin(progress * 590f) * minimumDimension * 0.005f * shakeStrength
    val shakeY = cos(progress * 730f) * minimumDimension * 0.003f * shakeStrength

    translate(left = shakeX, top = shakeY) {
        drawFlightTrail(progress, minimumDimension)
        drawLaunchPad(progress, minimumDimension)
        drawSmokeParticles(progress, scene.smoke, minimumDimension)
        drawSparkParticles(progress, scene.sparks, minimumDimension)

        if (progress < ROCKET_EXIT) {
            val pose = rocketPoseAt(progress, size, minimumDimension)
            val ignition = smoothStep(IGNITION_START, 0.105f, progress)
            if (ignition > 0f) {
                drawRocketFlame(
                    pose = pose,
                    minimumDimension = minimumDimension,
                    progress = progress,
                    alpha = ignition,
                )
            }
            drawRocket(pose, minimumDimension)
        }
    }

    val ignitionFlash = smoothStep(IGNITION_START, 0.075f, progress) *
        (1f - smoothStep(0.09f, 0.14f, progress))
    if (ignitionFlash > 0f) {
        val launchPoint = rocketPoseAt(LIFT_OFF_START, size, minimumDimension).exhaust
        drawCircle(
            color = Color(0xFFFFC857).copy(alpha = ignitionFlash * 0.24f),
            radius = minimumDimension * (0.08f + ignitionFlash * 0.04f),
            center = launchPoint,
        )
    }
}

private fun DrawScope.drawStars(
    stars: List<RocketStar>,
    sceneAlpha: Float,
    minimumDimension: Float,
) {
    stars.forEach { star ->
        val twinkle = 0.66f + 0.34f * sin(sceneAlpha * 18f + star.phase)
        drawCircle(
            color = star.color.copy(alpha = sceneAlpha * twinkle.coerceIn(0.3f, 1f)),
            radius = minimumDimension * star.radius,
            center = Offset(size.width * star.x, size.height * star.y),
        )
    }
}

private fun DrawScope.drawLaunchPad(
    progress: Float,
    minimumDimension: Float,
) {
    val padAlpha = (1f - smoothStep(0.48f, 0.66f, progress)).coerceIn(0f, 1f)
    if (padAlpha == 0f) return

    val pose = rocketPoseAt(LIFT_OFF_START, size, minimumDimension)
    val platformY = pose.position.y + minimumDimension * 0.105f
    val centerX = pose.position.x
    val metal = Color(0xFF8EA1AA).copy(alpha = padAlpha)
    val darkMetal = Color(0xFF43545D).copy(alpha = padAlpha)

    drawRoundRect(
        color = darkMetal,
        topLeft = Offset(centerX - minimumDimension * 0.15f, platformY),
        size = Size(minimumDimension * 0.30f, minimumDimension * 0.026f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(minimumDimension * 0.008f),
    )
    drawLine(
        color = metal,
        start = Offset(centerX - minimumDimension * 0.105f, platformY + minimumDimension * 0.02f),
        end = Offset(centerX - minimumDimension * 0.14f, platformY + minimumDimension * 0.09f),
        strokeWidth = minimumDimension * 0.012f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = metal,
        start = Offset(centerX + minimumDimension * 0.105f, platformY + minimumDimension * 0.02f),
        end = Offset(centerX + minimumDimension * 0.14f, platformY + minimumDimension * 0.09f),
        strokeWidth = minimumDimension * 0.012f,
        cap = StrokeCap.Round,
    )

    val towerX = centerX - minimumDimension * 0.18f
    val towerTop = platformY - minimumDimension * 0.31f
    drawLine(metal, Offset(towerX, towerTop), Offset(towerX, platformY), minimumDimension * 0.012f)
    drawLine(metal, Offset(towerX + minimumDimension * 0.045f, towerTop), Offset(towerX + minimumDimension * 0.045f, platformY), minimumDimension * 0.009f)
    repeat(5) { index ->
        val y = towerTop + minimumDimension * (0.045f + index * 0.055f)
        drawLine(
            color = darkMetal,
            start = Offset(towerX, y),
            end = Offset(towerX + minimumDimension * 0.045f, y + minimumDimension * 0.025f),
            strokeWidth = minimumDimension * 0.006f,
        )
    }
    drawLine(
        color = metal,
        start = Offset(towerX + minimumDimension * 0.04f, towerTop + minimumDimension * 0.07f),
        end = Offset(centerX - minimumDimension * 0.045f, towerTop + minimumDimension * 0.105f),
        strokeWidth = minimumDimension * 0.011f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawFlightTrail(
    progress: Float,
    minimumDimension: Float,
) {
    val flight = flightProgress(progress)
    if (flight <= 0f) return

    val segmentCount = 24
    val trailStart = (flight - 0.30f).coerceAtLeast(0f)
    repeat(segmentCount) { index ->
        val firstT = trailStart + (flight - trailStart) * index / segmentCount
        val secondT = trailStart + (flight - trailStart) * (index + 1) / segmentCount
        val first = rocketPositionAtFlight(firstT, size)
        val second = rocketPositionAtFlight(secondT, size)
        val alpha = ((index + 1f) / segmentCount).pow(1.7f) * (1f - smoothStep(0.62f, 0.72f, progress))
        drawLine(
            color = Color(0xFFFFD166).copy(alpha = alpha * 0.34f),
            start = first,
            end = second,
            strokeWidth = minimumDimension * (0.003f + index / segmentCount.toFloat() * 0.004f),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSmokeParticles(
    progress: Float,
    particles: List<RocketParticle>,
    minimumDimension: Float,
) {
    particles.forEach { particle ->
        val age = (progress - particle.emission) / particle.lifetime
        if (age !in 0f..1f) return@forEach

        val source = rocketPoseAt(particle.emission.coerceAtMost(ROCKET_EXIT), size, minimumDimension).exhaust
        val easedAge = 1f - (1f - age).pow(2)
        val position = Offset(
            x = source.x + minimumDimension * particle.velocityX * easedAge,
            y = source.y + minimumDimension * particle.velocityY * easedAge - minimumDimension * 0.028f * age,
        )
        val alpha = (1f - age).pow(1.5f) * 0.58f
        val radius = minimumDimension * particle.radius * (0.65f + age * 1.45f)
        drawCircle(
            color = particle.color.copy(alpha = alpha * 0.24f),
            radius = radius * 1.55f,
            center = position,
        )
        drawCircle(
            color = particle.color.copy(alpha = alpha),
            radius = radius,
            center = position,
        )
    }
}

private fun DrawScope.drawSparkParticles(
    progress: Float,
    particles: List<RocketParticle>,
    minimumDimension: Float,
) {
    particles.forEach { particle ->
        val age = (progress - particle.emission) / particle.lifetime
        if (age !in 0f..1f) return@forEach

        val source = rocketPoseAt(particle.emission.coerceAtMost(ROCKET_EXIT), size, minimumDimension).exhaust
        val position = Offset(
            x = source.x + minimumDimension * particle.velocityX * age,
            y = source.y + minimumDimension * particle.velocityY * age + minimumDimension * 0.11f * age * age,
        )
        val alpha = (1f - age).pow(1.8f)
        drawLine(
            color = particle.color.copy(alpha = alpha * 0.72f),
            start = position,
            end = Offset(
                x = position.x - minimumDimension * particle.velocityX * 0.08f,
                y = position.y - minimumDimension * particle.velocityY * 0.08f,
            ),
            strokeWidth = minimumDimension * particle.radius,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawRocketFlame(
    pose: RocketPose,
    minimumDimension: Float,
    progress: Float,
    alpha: Float,
) {
    val rocketWidth = minimumDimension * 0.092f
    val rocketHeight = rocketWidth * 2.18f
    val pulse = 0.82f + 0.18f * sin(progress * 210f)

    rotate(degrees = pose.rotation, pivot = pose.position) {
        val outerFlame = Path().apply {
            moveTo(pose.position.x - rocketWidth * 0.20f, pose.position.y + rocketHeight * 0.39f)
            quadraticTo(
                pose.position.x - rocketWidth * 0.32f,
                pose.position.y + rocketHeight * 0.64f,
                pose.position.x,
                pose.position.y + rocketHeight * (0.72f + 0.13f * pulse),
            )
            quadraticTo(
                pose.position.x + rocketWidth * 0.32f,
                pose.position.y + rocketHeight * 0.64f,
                pose.position.x + rocketWidth * 0.20f,
                pose.position.y + rocketHeight * 0.39f,
            )
            close()
        }
        drawPath(outerFlame, Color(0xFFFF6B35).copy(alpha = alpha * 0.95f))

        val innerFlame = Path().apply {
            moveTo(pose.position.x - rocketWidth * 0.10f, pose.position.y + rocketHeight * 0.42f)
            quadraticTo(
                pose.position.x,
                pose.position.y + rocketHeight * 0.60f,
                pose.position.x,
                pose.position.y + rocketHeight * (0.68f + 0.09f * pulse),
            )
            quadraticTo(
                pose.position.x + rocketWidth * 0.13f,
                pose.position.y + rocketHeight * 0.58f,
                pose.position.x + rocketWidth * 0.10f,
                pose.position.y + rocketHeight * 0.42f,
            )
            close()
        }
        drawPath(innerFlame, Color(0xFFFFE66D).copy(alpha = alpha))
    }
}

private fun DrawScope.drawRocket(
    pose: RocketPose,
    minimumDimension: Float,
) {
    val rocketWidth = minimumDimension * 0.092f
    val rocketHeight = rocketWidth * 2.18f
    val center = pose.position

    rotate(degrees = pose.rotation, pivot = center) {
        val leftFin = Path().apply {
            moveTo(center.x - rocketWidth * 0.33f, center.y + rocketHeight * 0.16f)
            lineTo(center.x - rocketWidth * 0.72f, center.y + rocketHeight * 0.46f)
            lineTo(center.x - rocketWidth * 0.24f, center.y + rocketHeight * 0.38f)
            close()
        }
        val rightFin = Path().apply {
            moveTo(center.x + rocketWidth * 0.33f, center.y + rocketHeight * 0.16f)
            lineTo(center.x + rocketWidth * 0.72f, center.y + rocketHeight * 0.46f)
            lineTo(center.x + rocketWidth * 0.24f, center.y + rocketHeight * 0.38f)
            close()
        }
        drawPath(leftFin, Color(0xFFE94F4F))
        drawPath(rightFin, Color(0xFFE94F4F))

        val body = Path().apply {
            moveTo(center.x, center.y - rocketHeight * 0.55f)
            cubicTo(
                center.x - rocketWidth * 0.45f,
                center.y - rocketHeight * 0.30f,
                center.x - rocketWidth * 0.43f,
                center.y + rocketHeight * 0.22f,
                center.x - rocketWidth * 0.23f,
                center.y + rocketHeight * 0.42f,
            )
            lineTo(center.x + rocketWidth * 0.23f, center.y + rocketHeight * 0.42f)
            cubicTo(
                center.x + rocketWidth * 0.43f,
                center.y + rocketHeight * 0.22f,
                center.x + rocketWidth * 0.45f,
                center.y - rocketHeight * 0.30f,
                center.x,
                center.y - rocketHeight * 0.55f,
            )
            close()
        }
        drawPath(body, Color(0xFFF4F7F8))
        drawPath(
            path = body,
            color = Color(0xFF32434B),
            style = Stroke(width = minimumDimension * 0.0045f),
        )

        val nose = Path().apply {
            moveTo(center.x, center.y - rocketHeight * 0.55f)
            quadraticTo(
                center.x - rocketWidth * 0.31f,
                center.y - rocketHeight * 0.34f,
                center.x - rocketWidth * 0.38f,
                center.y - rocketHeight * 0.20f,
            )
            lineTo(center.x + rocketWidth * 0.38f, center.y - rocketHeight * 0.20f)
            quadraticTo(
                center.x + rocketWidth * 0.31f,
                center.y - rocketHeight * 0.34f,
                center.x,
                center.y - rocketHeight * 0.55f,
            )
            close()
        }
        drawPath(nose, Color(0xFFE94F4F))

        drawCircle(
            color = Color(0xFF24333A),
            radius = rocketWidth * 0.24f,
            center = Offset(center.x, center.y - rocketHeight * 0.08f),
        )
        drawCircle(
            color = Color(0xFF7ED6DF),
            radius = rocketWidth * 0.17f,
            center = Offset(center.x, center.y - rocketHeight * 0.08f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.7f),
            radius = rocketWidth * 0.055f,
            center = Offset(
                center.x - rocketWidth * 0.055f,
                center.y - rocketHeight * 0.11f,
            ),
        )
    }
}

private fun rocketPoseAt(
    progress: Float,
    canvasSize: Size,
    minimumDimension: Float,
): RocketPose {
    val flight = flightProgress(progress)
    val position = rocketPositionAtFlight(flight, canvasSize)
    val tangent = rocketTangentAtFlight(flight, canvasSize)
    val rotation = Math.toDegrees(atan2(tangent.y.toDouble(), tangent.x.toDouble())).toFloat() + 90f
    val preLaunchJitter = if (flight == 0f && progress >= IGNITION_START) {
        Offset(
            x = sin(progress * 680f) * minimumDimension * 0.0028f,
            y = cos(progress * 530f) * minimumDimension * 0.0018f,
        )
    } else {
        Offset.Zero
    }
    val adjustedPosition = position + preLaunchJitter
    val rocketHeight = minimumDimension * 0.092f * 2.18f
    val angle = rotation * PI.toFloat() / 180f
    val exhaustVector = Offset(
        x = -sin(angle) * rocketHeight * 0.48f,
        y = cos(angle) * rocketHeight * 0.48f,
    )
    return RocketPose(
        position = adjustedPosition,
        exhaust = adjustedPosition + exhaustVector,
        rotation = rotation,
    )
}

private fun rocketPositionAtFlight(
    flightProgress: Float,
    canvasSize: Size,
): Offset {
    val t = flightProgress.coerceIn(0f, 1f).pow(1.42f)
    val inverse = 1f - t
    val start = Offset(canvasSize.width * 0.54f, canvasSize.height * 0.76f)
    val control = Offset(canvasSize.width * 0.40f, canvasSize.height * 0.36f)
    val end = Offset(canvasSize.width * 0.79f, -canvasSize.height * 0.16f)
    return Offset(
        x = inverse * inverse * start.x + 2f * inverse * t * control.x + t * t * end.x,
        y = inverse * inverse * start.y + 2f * inverse * t * control.y + t * t * end.y,
    )
}

private fun rocketTangentAtFlight(
    flightProgress: Float,
    canvasSize: Size,
): Offset {
    val t = flightProgress.coerceIn(0f, 1f).pow(1.42f)
    val start = Offset(canvasSize.width * 0.54f, canvasSize.height * 0.76f)
    val control = Offset(canvasSize.width * 0.40f, canvasSize.height * 0.36f)
    val end = Offset(canvasSize.width * 0.79f, -canvasSize.height * 0.16f)
    return Offset(
        x = 2f * (1f - t) * (control.x - start.x) + 2f * t * (end.x - control.x),
        y = 2f * (1f - t) * (control.y - start.y) + 2f * t * (end.y - control.y),
    )
}

private fun flightProgress(progress: Float): Float =
    ((progress - LIFT_OFF_START) / (ROCKET_EXIT - LIFT_OFF_START)).coerceIn(0f, 1f)

private fun createRocketScene(trigger: Int): RocketScene {
    val random = Random(trigger * 31 + 7)
    val smoke = List(68) { index ->
        val emission = IGNITION_START + index / 68f * 0.59f + random.nextFloat() * 0.012f
        RocketParticle(
            emission = emission,
            lifetime = 0.20f + random.nextFloat() * 0.14f,
            velocityX = (random.nextFloat() - 0.5f) * 0.24f,
            velocityY = 0.035f + random.nextFloat() * 0.15f,
            radius = 0.007f + random.nextFloat() * 0.010f,
            color = listOf(
                Color(0xFFDCE4E7),
                Color(0xFFB9C5CA),
                Color(0xFFF2F4F4),
            )[random.nextInt(3)],
        )
    }
    val sparks = List(52) { index ->
        val emission = 0.075f + index / 52f * 0.57f + random.nextFloat() * 0.015f
        RocketParticle(
            emission = emission,
            lifetime = 0.09f + random.nextFloat() * 0.10f,
            velocityX = (random.nextFloat() - 0.5f) * 0.35f,
            velocityY = 0.08f + random.nextFloat() * 0.21f,
            radius = 0.002f + random.nextFloat() * 0.0025f,
            color = if (random.nextBoolean()) Color(0xFFFFD166) else Color(0xFFFF8C42),
        )
    }
    val stars = List(44) {
        RocketStar(
            x = random.nextFloat(),
            y = random.nextFloat() * 0.72f,
            radius = 0.0012f + random.nextFloat() * 0.002f,
            phase = random.nextFloat() * PI.toFloat() * 2f,
            color = if (random.nextInt(4) == 0) Color(0xFFFFE5A5) else Color.White,
        )
    }
    return RocketScene(smoke = smoke, sparks = sparks, stars = stars)
}

private fun smoothStep(
    edge0: Float,
    edge1: Float,
    value: Float,
): Float {
    val normalized = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return normalized * normalized * (3f - 2f * normalized)
}

private data class RocketScene(
    val smoke: List<RocketParticle>,
    val sparks: List<RocketParticle>,
    val stars: List<RocketStar>,
)

private data class RocketParticle(
    val emission: Float,
    val lifetime: Float,
    val velocityX: Float,
    val velocityY: Float,
    val radius: Float,
    val color: Color,
)

private data class RocketStar(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val color: Color,
)

private data class RocketPose(
    val position: Offset,
    val exhaust: Offset,
    val rotation: Float,
)
