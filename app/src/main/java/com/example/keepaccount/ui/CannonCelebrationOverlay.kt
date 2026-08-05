package com.example.keepaccount.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import com.example.keepaccount.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CannonCelebrationOverlay(
    trigger: Int,
    onFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember(trigger) { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val scene = remember(trigger) {
        createCannonScene(Random(System.nanoTime() xor trigger.toLong()))
    }
    val successProgress = smoothStep(SUCCESS_START, SUCCESS_END, progress.value)

    LaunchedEffect(trigger) {
        coroutineScope {
            launch {
                var elapsed = 0L
                CANNON_SHOT_TIMES.forEach { shotTime ->
                    val target = (CANNON_DURATION_MILLIS * shotTime).toLong()
                    delay(target - elapsed)
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    elapsed = target
                }
                val impactTarget = (CANNON_DURATION_MILLIS * GUNDAM_IMPACT_TIME).toLong()
                delay((impactTarget - elapsed).coerceAtLeast(0L))
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(CANNON_DURATION_MILLIS, easing = LinearEasing),
            )
        }
        onFinished(trigger)
    }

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
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCannonScene(progress.value, scene)
        }
        if (successProgress > 0f) {
            GundamRelief(
                revealProgress = successProgress,
                timelineProgress = progress.value,
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .aspectRatio(GUNDAM_FACE_ASPECT_RATIO),
            )
        }
    }
}

@Composable
private fun GundamRelief(
    revealProgress: Float,
    timelineProgress: Float,
    modifier: Modifier = Modifier,
) {
    val painter = painterResource(R.drawable.gundam_face)
    val density = LocalDensity.current.density
    val reveal = revealProgress.coerceIn(0f, 1f)
    val turn = 1f - (1f - reveal).pow(3)
    val entranceScale = 0.64f + 0.36f * easeOutBack(reveal)
    val yaw = -48f * (1f - turn) + sin(reveal * PI.toFloat()) * 4f
    val pitch = 9f * (1f - turn)
    val revealAlpha = smoothStep(0f, 0.18f, reveal)
    val remainingTimeline = ((timelineProgress - SUCCESS_START) / (1f - SUCCESS_START)).coerceIn(0f, 1f)
    val idlePhase = remainingTimeline * PI.toFloat() * 4f
    val idleYaw = sin(idlePhase) * 2.4f * turn
    val idlePitch = cos(idlePhase) * 1.1f * turn
    val hover = sin(idlePhase) * 4.5f * turn
    val eyeBreath = (sin(remainingTimeline * PI.toFloat() * 3f - PI.toFloat() / 2f) + 1f) / 2f
    val impact = activationPulse(remainingTimeline, GUNDAM_IMPACT_PROGRESS, 0.13f)
    val breathingEyePower = smoothStep(0.28f, 0.58f, reveal) *
        (0.12f + 0.88f * smoothStep(0f, 1f, eyeBreath))
    val eyePower = maxOf(breathingEyePower, impact)
    val shake = sin(remainingTimeline * PI.toFloat() * 58f) * impact

    Box(
        modifier = modifier.graphicsLayer {
            alpha = revealAlpha
            scaleX = entranceScale
            scaleY = entranceScale
            rotationY = yaw + idleYaw + shake * 1.2f
            rotationX = pitch + idlePitch
            rotationZ = -2.2f * (1f - turn) + shake * 0.7f
            translationX = shake * 10f
            translationY = (1f - turn) * 54f + hover + cos(remainingTimeline * PI.toFloat() * 46f) * impact * 5f
            cameraDistance = 14f * density
            transformOrigin = TransformOrigin.Center
        },
    ) {
        val glitchStrength = (1f - smoothStep(0.02f, 0.20f, remainingTimeline)) * 0.34f
        if (glitchStrength > 0f) {
            val glitchJitter = sin(remainingTimeline * PI.toFloat() * 34f) * 9f
            Image(
                painter = painter,
                contentDescription = null,
                colorFilter = ColorFilter.tint(GUNDAM_GLITCH_CYAN, BlendMode.SrcIn),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = glitchStrength
                        translationX = 7f + abs(glitchJitter)
                        translationY = glitchJitter * 0.24f
                    },
            )
            Image(
                painter = painter,
                contentDescription = null,
                colorFilter = ColorFilter.tint(GUNDAM_GLITCH_RED, BlendMode.SrcIn),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = glitchStrength * 0.82f
                        translationX = -7f - abs(glitchJitter)
                        translationY = -glitchJitter * 0.18f
                    },
            )
        }

        repeat(GUNDAM_RELIEF_LAYERS) { layerIndex ->
            val depth = (GUNDAM_RELIEF_LAYERS - layerIndex).toFloat()
            Image(
                painter = painter,
                contentDescription = null,
                colorFilter = ColorFilter.tint(GUNDAM_DEPTH_COLOR, BlendMode.SrcIn),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = (0.18f + depth * 0.055f) * revealAlpha
                        translationX = depth * (1.25f + abs(yaw) * 0.055f)
                        translationY = depth * 1.45f
                        scaleX = 1f + depth * 0.0015f
                        scaleY = 1f + depth * 0.0015f
                    },
            )
        }

        Image(
            painter = painter,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    val sideShade = (0.08f + abs(yaw) / 48f * 0.20f) * revealAlpha
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Black.copy(alpha = sideShade),
                            0.42f to Color.Transparent,
                            1f to Color.White.copy(alpha = sideShade * 0.22f),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )

                    val shineCenter = size.width * (-0.18f + reveal * 1.36f)
                    val shineWidth = size.width * 0.19f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.04f * revealAlpha),
                                Color.White.copy(alpha = 0.30f * revealAlpha),
                                Color.White.copy(alpha = 0.04f * revealAlpha),
                                Color.Transparent,
                            ),
                            startX = shineCenter - shineWidth,
                            endX = shineCenter + shineWidth,
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                },
        )

        GundamActivationEffects(
            progress = remainingTimeline,
            modifier = Modifier.fillMaxSize(),
        )

        GundamEyeGlow(
            power = eyePower,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun GundamActivationEffects(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val energyProgress = smoothStep(0.12f, 0.34f, progress)
        val energyAlpha = energyProgress * (1f - smoothStep(0.43f, 0.56f, progress))
        val sensorCenter = gundamOffset(339f, 258f)
        val leftRoute = listOf(
            sensorCenter,
            gundamOffset(339f, 287f),
            gundamOffset(319f, 307f),
            gundamOffset(289f, 318f),
            gundamOffset(256f, 318f),
        )
        val rightRoute = listOf(
            sensorCenter,
            gundamOffset(339f, 287f),
            gundamOffset(359f, 307f),
            gundamOffset(389f, 318f),
            gundamOffset(420f, 318f),
        )
        if (energyAlpha > 0f) {
            drawEnergyRoute(leftRoute, energyProgress, energyAlpha)
            drawEnergyRoute(rightRoute, energyProgress, energyAlpha)
        }

        val scan = smoothStep(0.27f, 0.45f, progress)
        val scanAlpha = smoothStep(0.25f, 0.30f, progress) *
            (1f - smoothStep(0.46f, 0.55f, progress))
        if (scanAlpha > 0f) {
            val eyeLineY = size.height * 318f / GUNDAM_FACE_HEIGHT
            val centerX = size.width * 0.5f
            val leftX = lerp(centerX, size.width * 0.27f, scan)
            val rightX = lerp(centerX, size.width * 0.73f, scan)
            drawLine(
                color = GUNDAM_EYE_GLOW.copy(alpha = scanAlpha * 0.22f),
                start = Offset(leftX, eyeLineY),
                end = Offset(rightX, eyeLineY),
                strokeWidth = size.minDimension * 0.035f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = scanAlpha * 0.92f),
                start = Offset(leftX, eyeLineY),
                end = Offset(rightX, eyeLineY),
                strokeWidth = size.minDimension * 0.0042f,
                cap = StrokeCap.Round,
            )
            drawCircle(GUNDAM_EYE_GLOW.copy(alpha = scanAlpha), size.minDimension * 0.012f, Offset(leftX, eyeLineY))
            drawCircle(GUNDAM_EYE_GLOW.copy(alpha = scanAlpha), size.minDimension * 0.012f, Offset(rightX, eyeLineY))
        }

        val shock = ((progress - GUNDAM_IMPACT_PROGRESS) / 0.23f).coerceIn(0f, 1f)
        if (progress >= GUNDAM_IMPACT_PROGRESS && shock < 1f) {
            val easedShock = 1f - (1f - shock).pow(2)
            val center = Offset(size.width / 2f, size.height * 0.51f)
            repeat(2) { ringIndex ->
                val delayed = (shock - ringIndex * 0.16f).coerceIn(0f, 1f)
                if (delayed > 0f) {
                    drawCircle(
                        color = GUNDAM_EYE_GLOW.copy(alpha = (1f - delayed) * (0.72f - ringIndex * 0.18f)),
                        radius = size.minDimension * (0.10f + delayed * (0.47f + ringIndex * 0.08f)),
                        center = center,
                        style = Stroke(width = size.minDimension * (0.008f - ringIndex * 0.002f)),
                    )
                }
            }
            repeat(12) { index ->
                val angle = index * (PI.toFloat() * 2f / 12f)
                val startRadius = size.minDimension * (0.16f + easedShock * 0.08f)
                val endRadius = startRadius + size.minDimension * 0.16f * (1f - shock)
                drawLine(
                    color = if (index % 2 == 0) {
                        GUNDAM_EYE_GLOW.copy(alpha = (1f - shock) * 0.76f)
                    } else {
                        GUNDAM_FIN_GLOW.copy(alpha = (1f - shock) * 0.70f)
                    },
                    start = Offset(center.x + cos(angle) * startRadius, center.y + sin(angle) * startRadius),
                    end = Offset(center.x + cos(angle) * endRadius, center.y + sin(angle) * endRadius),
                    strokeWidth = size.minDimension * 0.004f,
                    cap = StrokeCap.Round,
                )
            }
        }

        val finGlint = activationPulse(progress, 0.63f, 0.22f)
        if (finGlint > 0f) {
            drawFinGlint(gundamOffset(158f, 113f), finGlint)
            drawFinGlint(gundamOffset(517f, 113f), finGlint * 0.92f)
        }

        repeat(GUNDAM_ENERGY_PARTICLES) { index ->
            val start = 0.52f + index * 0.018f
            val local = ((progress - start) / 0.43f).coerceIn(0f, 1f)
            if (progress >= start && local < 1f) {
                val seed = (index * 0.6180339f) % 1f
                val baseX = size.width * (0.18f + seed * 0.64f)
                val drift = sin(index * 2.31f + local * PI.toFloat() * 2f) * size.width * 0.025f
                val point = Offset(
                    x = baseX + drift,
                    y = size.height * (0.82f - local * 0.62f),
                )
                val alpha = sin(local * PI.toFloat()).coerceAtLeast(0f)
                val color = if (index % 3 == 0) GUNDAM_FIN_GLOW else GUNDAM_EYE_GLOW
                drawLine(
                    color = color.copy(alpha = alpha * 0.38f),
                    start = Offset(point.x, point.y + size.minDimension * 0.035f),
                    end = point,
                    strokeWidth = size.minDimension * 0.004f,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = color.copy(alpha = alpha * 0.90f),
                    radius = size.minDimension * (0.004f + index % 3 * 0.0015f),
                    center = point,
                )
            }
        }
    }
}

private fun DrawScope.gundamOffset(x: Float, y: Float): Offset = Offset(
    x = size.width * x / GUNDAM_FACE_WIDTH,
    y = size.height * y / GUNDAM_FACE_HEIGHT,
)

private fun DrawScope.drawEnergyRoute(
    points: List<Offset>,
    progress: Float,
    alpha: Float,
) {
    val segmentPosition = progress.coerceIn(0f, 1f) * points.lastIndex
    repeat(points.lastIndex) { index ->
        val part = (segmentPosition - index).coerceIn(0f, 1f)
        if (part > 0f) {
            val start = points[index]
            val target = points[index + 1]
            val end = Offset(
                x = lerp(start.x, target.x, part),
                y = lerp(start.y, target.y, part),
            )
            drawLine(
                color = GUNDAM_EYE_GLOW.copy(alpha = alpha * 0.18f),
                start = start,
                end = end,
                strokeWidth = size.minDimension * 0.020f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = alpha * 0.88f),
                start = start,
                end = end,
                strokeWidth = size.minDimension * 0.0038f,
                cap = StrokeCap.Round,
            )
        }
    }
    val activeSegment = segmentPosition.toInt().coerceAtMost(points.lastIndex - 1)
    val activeProgress = (segmentPosition - activeSegment).coerceIn(0f, 1f)
    val head = Offset(
        x = lerp(points[activeSegment].x, points[activeSegment + 1].x, activeProgress),
        y = lerp(points[activeSegment].y, points[activeSegment + 1].y, activeProgress),
    )
    drawCircle(GUNDAM_EYE_GLOW.copy(alpha = alpha * 0.34f), size.minDimension * 0.020f, head)
    drawCircle(Color.White.copy(alpha = alpha), size.minDimension * 0.006f, head)
}

private fun DrawScope.drawFinGlint(center: Offset, power: Float) {
    val longRadius = size.minDimension * 0.065f * power
    val shortRadius = size.minDimension * 0.028f * power
    drawLine(
        color = GUNDAM_FIN_GLOW.copy(alpha = power),
        start = Offset(center.x - longRadius, center.y),
        end = Offset(center.x + longRadius, center.y),
        strokeWidth = size.minDimension * 0.004f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.White.copy(alpha = power),
        start = Offset(center.x, center.y - longRadius),
        end = Offset(center.x, center.y + longRadius),
        strokeWidth = size.minDimension * 0.004f,
        cap = StrokeCap.Round,
    )
    drawCircle(GUNDAM_FIN_GLOW.copy(alpha = power * 0.28f), shortRadius, center)
    drawCircle(Color.White.copy(alpha = power), size.minDimension * 0.006f, center)
}

@Composable
private fun GundamEyeGlow(
    power: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val leftEye = gundamPath(
            225f to 297f,
            289f to 316f,
            288f to 329f,
            256f to 337f,
            226f to 323f,
        )
        val rightEye = gundamPath(
            446f to 297f,
            384f to 316f,
            385f to 330f,
            416f to 337f,
            446f to 323f,
        )
        val sensor = gundamPath(
            334f to 237f,
            344f to 237f,
            344f to 279f,
            334f to 279f,
        )

        drawGlowPath(leftEye, power, GUNDAM_EYE_STROKE_SCALE)
        drawGlowPath(rightEye, power, GUNDAM_EYE_STROKE_SCALE)
        drawGlowPath(sensor, power * 0.88f, GUNDAM_SENSOR_STROKE_SCALE)
    }
}

private fun DrawScope.gundamPath(vararg points: Pair<Float, Float>): Path {
    val targetWidth = size.width
    val targetHeight = size.height
    return Path().apply {
        points.forEachIndexed { index, (x, y) ->
            val pointX = targetWidth * x / GUNDAM_FACE_WIDTH
            val pointY = targetHeight * y / GUNDAM_FACE_HEIGHT
            if (index == 0) moveTo(pointX, pointY) else lineTo(pointX, pointY)
        }
        close()
    }
}

private fun DrawScope.drawGlowPath(
    path: Path,
    power: Float,
    strokeScale: Float,
) {
    if (power <= 0f) return
    val stroke = size.minDimension * strokeScale
    drawPath(
        path = path,
        color = GUNDAM_EYE_GLOW.copy(alpha = 0.16f * power),
        style = Stroke(width = stroke * 7.2f, cap = StrokeCap.Round),
    )
    drawPath(
        path = path,
        color = GUNDAM_EYE_GLOW.copy(alpha = 0.32f * power),
        style = Stroke(width = stroke * 4.2f, cap = StrokeCap.Round),
    )
    drawPath(
        path = path,
        color = GUNDAM_EYE_GLOW.copy(alpha = 0.52f * power),
        style = Stroke(width = stroke * 2.2f, cap = StrokeCap.Round),
    )
    drawPath(
        path = path,
        color = GUNDAM_EYE_GLOW.copy(alpha = 0.72f * power),
        style = Fill,
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.92f * power),
        style = Stroke(width = stroke * 0.48f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawCannonScene(progress: Float, scene: CannonScene) {
    val minimumDimension = size.minDimension
    val screenCenter = Offset(size.width / 2f, size.height / 2f)
    val enter = smoothStep(0f, CANNON_ENTER_END, progress)
    val exit = smoothStep(CANNON_EXIT_START, CANNON_EXIT_END, progress)
    val cannonSize = minimumDimension * 0.105f
    val leftTargetX = minimumDimension * 0.13f
    val rightTargetX = size.width - minimumDimension * 0.13f
    val leftOutsideX = -minimumDimension * 0.22f
    val rightOutsideX = size.width + minimumDimension * 0.22f
    val muzzles = ArrayList<Offset>(CANNON_COUNT)

    CANNON_ROW_Y.forEachIndexed { rowIndex, rowY ->
        val recoil = CANNON_SHOT_TIMES.maxOf { shotTime -> shotPulse(progress, shotTime) }
        val enteredX = lerp(leftOutsideX, leftTargetX, enter)
        val x = lerp(enteredX, leftOutsideX, exit) - minimumDimension * 0.018f * recoil
        val center = Offset(x, size.height * rowY)
        val muzzle = drawCannonCart(
            center = center,
            target = screenCenter,
            cannonSize = cannonSize,
        )
        muzzles += muzzle
        drawCannonShotEffects(progress, muzzle, screenCenter, minimumDimension)
    }

    CANNON_ROW_Y.forEachIndexed { rowIndex, rowY ->
        val recoil = CANNON_SHOT_TIMES.maxOf { shotTime -> shotPulse(progress, shotTime) }
        val enteredX = lerp(rightOutsideX, rightTargetX, enter)
        val x = lerp(enteredX, rightOutsideX, exit) + minimumDimension * 0.018f * recoil
        val center = Offset(x, size.height * rowY)
        val muzzle = drawCannonCart(
            center = center,
            target = screenCenter,
            cannonSize = cannonSize,
        )
        muzzles += muzzle
        drawCannonShotEffects(progress, muzzle, screenCenter, minimumDimension)
    }

    scene.particles.forEach { particle ->
        val shotTime = CANNON_SHOT_TIMES[particle.salvoIndex]
        val localProgress = ((progress - shotTime) / PARTICLE_DURATION).coerceIn(0f, 1f)
        if (progress < shotTime || localProgress >= 1f) return@forEach
        val muzzle = muzzles[particle.cannonIndex]
        val baseAngle = atan2(screenCenter.y - muzzle.y, screenCenter.x - muzzle.x)
        val angle = baseAngle + particle.angleOffset
        val eased = 1f - (1f - localProgress).pow(2)
        val distance = minimumDimension * particle.speed * eased
        val point = Offset(
            x = muzzle.x + cos(angle) * distance,
            y = muzzle.y + sin(angle) * distance + minimumDimension * 0.10f * localProgress * localProgress,
        )
        val alpha = (1f - localProgress).pow(1.25f)
        val tailLength = minimumDimension * particle.size * 7.5f * (1f - localProgress)
        drawLine(
            color = particle.color.copy(alpha = alpha * 0.66f),
            start = Offset(point.x - cos(angle) * tailLength, point.y - sin(angle) * tailLength),
            end = point,
            strokeWidth = minimumDimension * particle.size,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = particle.color.copy(alpha = alpha),
            radius = minimumDimension * particle.size * 1.25f,
            center = point,
        )
    }

    drawSuccessBurst(progress, screenCenter, minimumDimension)
}

private fun DrawScope.drawCannonCart(
    center: Offset,
    target: Offset,
    cannonSize: Float,
): Offset {
    val outline = Color(0xFF30343A)
    val barrelBlue = Color(0xFF249AF2)
    val muzzleOrange = Color(0xFFFF6542)
    val wheelAmber = Color(0xFF9B651F)
    val highlight = Color(0xFFEAF6FF)
    val pivot = Offset(center.x, center.y - cannonSize * 0.10f)
    val angle = atan2(target.y - pivot.y, target.x - pivot.x)
    val direction = Offset(cos(angle), sin(angle))
    val normal = Offset(-direction.y, direction.x)
    val upperNormal = if (normal.y <= 0f) normal else Offset(-normal.x, -normal.y)
    val lowerNormal = if (normal.y >= 0f) normal else Offset(-normal.x, -normal.y)

    val wheelCenter = moveAlongAndAcross(
        origin = pivot,
        direction = direction,
        normal = lowerNormal,
        distance = -cannonSize * 0.16f,
        offset = cannonSize * 0.22f,
    )

    val barrelStart = moveAlong(pivot, direction, -cannonSize * 0.14f)
    val barrelEnd = moveAlong(pivot, direction, cannonSize * 0.84f)
    drawLine(
        color = outline,
        start = barrelStart,
        end = barrelEnd,
        strokeWidth = cannonSize * 0.64f,
        cap = StrokeCap.Butt,
    )
    drawCircle(
        color = outline,
        radius = cannonSize * 0.32f,
        center = barrelStart,
    )
    val innerBarrelStart = moveAlong(pivot, direction, -cannonSize * 0.10f)
    drawLine(
        color = barrelBlue,
        start = innerBarrelStart,
        end = barrelEnd,
        strokeWidth = cannonSize * 0.49f,
        cap = StrokeCap.Butt,
    )
    drawCircle(
        color = barrelBlue,
        radius = cannonSize * 0.245f,
        center = innerBarrelStart,
    )

    drawLine(
        color = highlight,
        start = moveAlongAndAcross(
            pivot,
            direction,
            upperNormal,
            cannonSize * 0.02f,
            cannonSize * 0.13f,
        ),
        end = moveAlongAndAcross(
            pivot,
            direction,
            upperNormal,
            cannonSize * 0.42f,
            cannonSize * 0.13f,
        ),
        strokeWidth = cannonSize * 0.052f,
        cap = StrokeCap.Round,
    )

    val muzzleCenter = moveAlong(pivot, direction, cannonSize * 0.84f)
    val muzzleBandStart = Offset(
        x = muzzleCenter.x - normal.x * cannonSize * 0.38f,
        y = muzzleCenter.y - normal.y * cannonSize * 0.38f,
    )
    val muzzleBandEnd = Offset(
        x = muzzleCenter.x + normal.x * cannonSize * 0.38f,
        y = muzzleCenter.y + normal.y * cannonSize * 0.38f,
    )
    drawLine(
        color = outline,
        start = muzzleBandStart,
        end = muzzleBandEnd,
        strokeWidth = cannonSize * 0.24f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = muzzleOrange,
        start = Offset(
            x = muzzleCenter.x - normal.x * cannonSize * 0.33f,
            y = muzzleCenter.y - normal.y * cannonSize * 0.33f,
        ),
        end = Offset(
            x = muzzleCenter.x + normal.x * cannonSize * 0.33f,
            y = muzzleCenter.y + normal.y * cannonSize * 0.33f,
        ),
        strokeWidth = cannonSize * 0.14f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = highlight,
        start = Offset(
            x = muzzleCenter.x - normal.x * cannonSize * 0.22f - direction.x * cannonSize * 0.035f,
            y = muzzleCenter.y - normal.y * cannonSize * 0.22f - direction.y * cannonSize * 0.035f,
        ),
        end = Offset(
            x = muzzleCenter.x + normal.x * cannonSize * 0.02f - direction.x * cannonSize * 0.035f,
            y = muzzleCenter.y + normal.y * cannonSize * 0.02f - direction.y * cannonSize * 0.035f,
        ),
        strokeWidth = cannonSize * 0.035f,
        cap = StrokeCap.Round,
    )

    val wheelRadius = cannonSize * 0.34f
    drawCircle(outline, wheelRadius, wheelCenter)
    drawCircle(wheelAmber, wheelRadius * 0.80f, wheelCenter)
    drawCircle(outline, wheelRadius * 0.60f, wheelCenter)
    repeat(6) { index ->
        val detailAngle = index * (PI.toFloat() / 3f)
        drawCircle(
            color = highlight,
            radius = wheelRadius * 0.085f,
            center = Offset(
                x = wheelCenter.x + cos(detailAngle) * wheelRadius * 0.36f,
                y = wheelCenter.y + sin(detailAngle) * wheelRadius * 0.36f,
            ),
        )
    }
    drawCircle(highlight, wheelRadius * 0.25f, wheelCenter)
    drawCircle(muzzleOrange, wheelRadius * 0.11f, wheelCenter)

    val muzzle = moveAlong(muzzleCenter, direction, cannonSize * 0.16f)
    return muzzle
}

private fun moveAlong(origin: Offset, direction: Offset, distance: Float): Offset = Offset(
    x = origin.x + direction.x * distance,
    y = origin.y + direction.y * distance,
)

private fun moveAlongAndAcross(
    origin: Offset,
    direction: Offset,
    normal: Offset,
    distance: Float,
    offset: Float,
): Offset = Offset(
    x = origin.x + direction.x * distance + normal.x * offset,
    y = origin.y + direction.y * distance + normal.y * offset,
)

private fun DrawScope.drawCannonShotEffects(
    progress: Float,
    muzzle: Offset,
    target: Offset,
    minimumDimension: Float,
) {
    val direction = atan2(target.y - muzzle.y, target.x - muzzle.x)
    CANNON_SHOT_TIMES.forEach { shotTime ->
        val flash = flashPulse(progress, shotTime)
        if (flash > 0f) {
            drawCircle(
                color = Color(0xFFFFC857).copy(alpha = flash * 0.34f),
                radius = minimumDimension * (0.018f + 0.035f * (1f - flash)),
                center = muzzle,
            )
            repeat(7) { index ->
                val angle = direction - 0.72f + index * 0.24f
                val length = minimumDimension * (0.025f + flash * 0.035f)
                drawLine(
                    color = Color(0xFFFFE39A).copy(alpha = flash),
                    start = muzzle,
                    end = Offset(muzzle.x + cos(angle) * length, muzzle.y + sin(angle) * length),
                    strokeWidth = minimumDimension * 0.005f,
                    cap = StrokeCap.Round,
                )
            }
        }

        val smoke = ((progress - shotTime - 0.018f) / SMOKE_DURATION).coerceIn(0f, 1f)
        if (progress >= shotTime + 0.018f && smoke < 1f) {
            repeat(3) { index ->
                val distance = minimumDimension * (0.018f + index * 0.014f + smoke * 0.035f)
                val perpendicular = (index - 1) * minimumDimension * 0.012f
                val point = Offset(
                    x = muzzle.x + cos(direction) * distance - sin(direction) * perpendicular,
                    y = muzzle.y + sin(direction) * distance + cos(direction) * perpendicular - minimumDimension * 0.018f * smoke,
                )
                drawCircle(
                    color = Color(0xFFD7E4DC).copy(alpha = (1f - smoke) * 0.48f),
                    radius = minimumDimension * (0.010f + smoke * 0.016f + index * 0.003f),
                    center = point,
                )
            }
        }
    }
}

private fun DrawScope.drawSuccessBurst(progress: Float, center: Offset, minimumDimension: Float) {
    val reveal = smoothStep(SUCCESS_START, SUCCESS_END, progress)
    if (reveal <= 0f) return
    val ringProgress = ((progress - SUCCESS_START) / (1f - SUCCESS_START)).coerceIn(0f, 1f)
    drawCircle(
        color = Color(0xFFFFC857).copy(alpha = (1f - ringProgress) * 0.58f),
        radius = minimumDimension * (0.08f + ringProgress * 0.18f),
        center = center,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = minimumDimension * 0.005f),
    )
    repeat(16) { index ->
        val angle = index * (PI * 2 / 16).toFloat()
        val startRadius = minimumDimension * (0.115f + reveal * 0.018f)
        val endRadius = startRadius + minimumDimension * 0.060f * reveal
        drawLine(
            color = if (index % 2 == 0) {
                Color(0xFFFFC857).copy(alpha = reveal * 0.82f)
            } else {
                Color(0xFF249AF2).copy(alpha = reveal * 0.74f)
            },
            start = Offset(center.x + cos(angle) * startRadius, center.y + sin(angle) * startRadius),
            end = Offset(center.x + cos(angle) * endRadius, center.y + sin(angle) * endRadius),
            strokeWidth = minimumDimension * 0.004f,
            cap = StrokeCap.Round,
        )
    }
}

private fun createCannonScene(random: Random): CannonScene {
    val particles = buildList {
        repeat(CANNON_COUNT) { cannonIndex ->
            CANNON_SHOT_TIMES.indices.forEach { salvoIndex ->
                repeat(PARTICLES_PER_SHOT) {
                    add(
                        CannonParticle(
                            cannonIndex = cannonIndex,
                            salvoIndex = salvoIndex,
                            angleOffset = -0.86f + random.nextFloat() * 1.72f,
                            speed = 0.26f + random.nextFloat() * 0.34f,
                            size = 0.0027f + random.nextFloat() * 0.0031f,
                            color = Color.hsv(
                                hue = random.nextFloat() * 360f,
                                saturation = 0.72f + random.nextFloat() * 0.28f,
                                value = 0.72f + random.nextFloat() * 0.28f,
                            ),
                        ),
                    )
                }
            }
        }
    }
    return CannonScene(particles = particles)
}

private fun activationPulse(progress: Float, center: Float, duration: Float): Float {
    val local = ((progress - center + duration / 2f) / duration).coerceIn(0f, 1f)
    return if (progress < center - duration / 2f || progress > center + duration / 2f) {
        0f
    } else {
        sin(local * PI.toFloat())
    }
}

private fun shotPulse(progress: Float, shotTime: Float): Float {
    val local = ((progress - shotTime) / RECOIL_DURATION).coerceIn(0f, 1f)
    return if (progress < shotTime || local >= 1f) 0f else sin(local * PI.toFloat())
}

private fun flashPulse(progress: Float, shotTime: Float): Float {
    val local = ((progress - shotTime) / FLASH_DURATION).coerceIn(0f, 1f)
    return if (progress < shotTime || local >= 1f) 0f else (1f - local).pow(1.6f)
}

private fun smoothStep(start: Float, end: Float, value: Float): Float {
    val normalized = ((value - start) / (end - start)).coerceIn(0f, 1f)
    return normalized * normalized * (3f - 2f * normalized)
}

private fun lerp(start: Float, end: Float, progress: Float): Float = start + (end - start) * progress

private fun easeOutBack(progress: Float): Float {
    val shifted = progress.coerceIn(0f, 1f) - 1f
    return 1f + GUNDAM_BACK_C3 * shifted.pow(3) + GUNDAM_BACK_C1 * shifted.pow(2)
}

private data class CannonScene(
    val particles: List<CannonParticle>,
)

private data class CannonParticle(
    val cannonIndex: Int,
    val salvoIndex: Int,
    val angleOffset: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
)

private val CANNON_ROW_Y = floatArrayOf(0.22f, 0.37f, 0.63f, 0.78f)
private val CANNON_SHOT_TIMES = floatArrayOf(0.193f, 0.34f)
private const val CANNON_COUNT = 8
private const val PARTICLES_PER_SHOT = 18
private const val CANNON_DURATION_MILLIS = 6_200
private const val CANNON_ENTER_END = 0.124f
private const val CANNON_EXIT_START = 0.419f
private const val CANNON_EXIT_END = 0.537f
private const val RECOIL_DURATION = 0.070f
private const val FLASH_DURATION = 0.040f
private const val SMOKE_DURATION = 0.108f
private const val PARTICLE_DURATION = 0.186f
private const val SUCCESS_START = 0.5161f
private const val SUCCESS_END = 0.7516f
private const val GUNDAM_FACE_WIDTH = 675f
private const val GUNDAM_FACE_HEIGHT = 598f
private const val GUNDAM_FACE_ASPECT_RATIO = GUNDAM_FACE_WIDTH / GUNDAM_FACE_HEIGHT
private const val GUNDAM_RELIEF_LAYERS = 5
private const val GUNDAM_EYE_STROKE_SCALE = 0.006f
private const val GUNDAM_SENSOR_STROKE_SCALE = 0.0048f
private const val GUNDAM_IMPACT_PROGRESS = 0.44f
private const val GUNDAM_IMPACT_TIME = SUCCESS_START + (1f - SUCCESS_START) * GUNDAM_IMPACT_PROGRESS
private const val GUNDAM_ENERGY_PARTICLES = 16
private const val GUNDAM_BACK_C1 = 1.70158f
private const val GUNDAM_BACK_C3 = GUNDAM_BACK_C1 + 1f
private val GUNDAM_DEPTH_COLOR = Color(0xFF111923)
private val GUNDAM_EYE_GLOW = Color(0xFF5CFF9A)
private val GUNDAM_FIN_GLOW = Color(0xFFFFD45C)
private val GUNDAM_GLITCH_CYAN = Color(0xFF27D9FF)
private val GUNDAM_GLITCH_RED = Color(0xFFFF345F)
