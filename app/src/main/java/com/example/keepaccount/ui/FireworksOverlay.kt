package com.example.keepaccount.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

internal enum class FireworksEffect {
    DIRECT_BURST,
    LAUNCH,
}

@Composable
internal fun FireworksOverlay(
    trigger: Int,
    effect: FireworksEffect,
    onFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember(trigger, effect) { Animatable(0f) }
    val animation = remember(trigger, effect) {
        val random = Random(System.nanoTime() xor trigger.toLong())
        if (effect == FireworksEffect.LAUNCH) createLaunchFireworkAnimation(random) else createDirectFireworkAnimation(random)
    }

    LaunchedEffect(trigger, effect) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = animation.durationMillis, easing = LinearEasing),
        )
        onFinished(trigger)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val minimumDimension = size.minDimension
        animation.bursts.forEach { burst ->
            if (progress.value < burst.launchDelay) return@forEach
            val center = Offset(size.width * burst.centerX, size.height * burst.centerY)
            val launchEnd = burst.launchDelay + burst.launchDuration

            if (progress.value < launchEnd) {
                val launchProgress = ((progress.value - burst.launchDelay) / burst.launchDuration).coerceIn(0f, 1f)
                val easedLaunch = 1f - (1f - launchProgress).pow(2)
                val start = Offset(size.width * burst.launchX, size.height * 1.04f)
                val curve = minimumDimension * burst.launchCurve * sin(launchProgress * PI.toFloat())
                val point = Offset(
                    x = start.x + (center.x - start.x) * launchProgress + curve,
                    y = start.y + (center.y - start.y) * easedLaunch,
                )
                val tailLength = minimumDimension * (0.075f - launchProgress * 0.025f)
                val tail = Offset(point.x - curve * 0.12f, point.y + tailLength)
                val launchAlpha = (0.75f + 0.25f * sin(launchProgress * 26f)).coerceIn(0.55f, 1f)

                drawLine(
                    color = burst.flashColor.copy(alpha = launchAlpha * 0.56f),
                    start = tail,
                    end = point,
                    strokeWidth = minimumDimension * 0.0034f,
                    cap = StrokeCap.Round,
                )
                repeat(4) { sparkIndex ->
                    val fraction = (sparkIndex + 1) / 5f
                    drawCircle(
                        color = burst.flashColor.copy(alpha = launchAlpha * (1f - fraction) * 0.55f),
                        radius = minimumDimension * (0.0028f - sparkIndex * 0.0004f),
                        center = Offset(
                            x = point.x - curve * 0.04f * sparkIndex,
                            y = point.y + tailLength * fraction,
                        ),
                    )
                }
                drawCircle(
                    color = burst.flashColor.copy(alpha = launchAlpha * 0.22f),
                    radius = minimumDimension * 0.010f,
                    center = point,
                )
                drawCircle(
                    color = Color.White.copy(alpha = launchAlpha),
                    radius = minimumDimension * 0.0042f,
                    center = point,
                )
                return@forEach
            }

            val localProgress = ((progress.value - launchEnd) / burst.explosionDuration).coerceIn(0f, 1f)
            if (localProgress >= 1f) return@forEach
            val easedProgress = 1f - (1f - localProgress).pow(2)
            val fade = (1f - localProgress).pow(1.35f)

            if (localProgress < 0.28f) {
                drawCircle(
                    color = burst.flashColor.copy(alpha = (1f - localProgress / 0.28f) * 0.55f),
                    radius = minimumDimension * 0.052f * easedProgress,
                    center = center,
                    style = Stroke(width = minimumDimension * 0.0022f),
                )
            }

            burst.particles.forEach { particle ->
                val directionX = cos(particle.angle)
                val directionY = sin(particle.angle)
                val distance = minimumDimension * particle.speed * easedProgress
                val gravity = minimumDimension * 0.12f * localProgress * localProgress
                val point = Offset(
                    x = center.x + directionX * distance,
                    y = center.y + directionY * distance + gravity,
                )
                val twinkle = 0.68f + 0.32f * abs(sin(localProgress * 18f + particle.phase))
                val alpha = (fade * twinkle).coerceIn(0f, 1f)
                val radius = minimumDimension * particle.radius
                val tailLength = minimumDimension * particle.tailLength * (1f - localProgress)
                val tail = Offset(
                    x = point.x - directionX * tailLength,
                    y = point.y - directionY * tailLength,
                )

                drawLine(
                    color = particle.color.copy(alpha = alpha * 0.48f),
                    start = tail,
                    end = point,
                    strokeWidth = radius * 0.75f,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = particle.color.copy(alpha = alpha * 0.18f),
                    radius = radius * 2.2f,
                    center = point,
                )
                drawCircle(
                    color = particle.color.copy(alpha = alpha),
                    radius = radius,
                    center = point,
                )
            }
        }
    }
}

private fun createDirectFireworkAnimation(random: Random): FireworkAnimation = FireworkAnimation(
    durationMillis = DIRECT_FIREWORK_DURATION_MILLIS,
    bursts = List(DIRECT_FIREWORK_BURST_COUNT) { index ->
        val centerY = when (index % 3) {
            0 -> 0.09f + random.nextFloat() * 0.22f
            1 -> 0.37f + random.nextFloat() * 0.24f
            else -> 0.67f + random.nextFloat() * 0.22f
        }
        createFireworkBurst(
            random = random,
            launchDelay = index * 0.039f + random.nextFloat() * 0.014f,
            launchDuration = 0f,
            explosionDuration = 0.24f + random.nextFloat() * 0.07f,
            centerY = centerY,
        )
    },
)

private fun createLaunchFireworkAnimation(random: Random): FireworkAnimation {
    var nextLaunchMillis = 0f
    val timedBursts = List(LAUNCH_FIREWORK_BURST_COUNT) {
        val launchDurationMillis = random.nextInt(560, 801).toFloat()
        val explosionDurationMillis = random.nextInt(720, 1_021).toFloat()
        createFireworkBurst(
            random = random,
            launchDelay = nextLaunchMillis,
            launchDuration = launchDurationMillis,
            explosionDuration = explosionDurationMillis,
        ).also {
            nextLaunchMillis += random.nextInt(170, 331)
        }
    }
    val totalDurationMillis = timedBursts.maxOf {
        it.launchDelay + it.launchDuration + it.explosionDuration
    }.toInt() + 80
    return FireworkAnimation(
        durationMillis = totalDurationMillis,
        bursts = timedBursts.map { burst ->
            burst.copy(
                launchDelay = burst.launchDelay / totalDurationMillis,
                launchDuration = burst.launchDuration / totalDurationMillis,
                explosionDuration = burst.explosionDuration / totalDurationMillis,
            )
        },
    )
}

private fun createFireworkBurst(
    random: Random,
    launchDelay: Float,
    launchDuration: Float,
    explosionDuration: Float,
    centerY: Float? = null,
): FireworkBurst {
        val primaryHue = random.nextFloat() * 360f
        val secondaryHue = (primaryHue + random.nextInt(55, 181)) % 360f
        val primary = randomFireworkColor(random, primaryHue)
        val secondary = randomFireworkColor(random, secondaryHue)
        val centerX = 0.12f + random.nextFloat() * 0.76f
        return FireworkBurst(
            centerX = centerX,
            centerY = centerY ?: (0.12f + random.nextFloat() * 0.40f),
            launchX = (centerX - 0.12f + random.nextFloat() * 0.24f).coerceIn(0.06f, 0.94f),
            launchCurve = -0.045f + random.nextFloat() * 0.09f,
            launchDelay = launchDelay,
            launchDuration = launchDuration,
            explosionDuration = explosionDuration,
            flashColor = if (random.nextBoolean()) primary else secondary,
            particles = List(random.nextInt(34, 49)) {
                FireworkParticle(
                    angle = random.nextFloat() * (PI * 2).toFloat(),
                    speed = 0.17f + random.nextFloat() * 0.20f,
                    radius = 0.0032f + random.nextFloat() * 0.0026f,
                    tailLength = 0.026f + random.nextFloat() * 0.034f,
                    phase = random.nextFloat() * (PI * 2).toFloat(),
                    color = if (random.nextBoolean()) primary else secondary,
                )
            },
        )
    }

private fun randomFireworkColor(random: Random, hue: Float): Color = Color.hsv(
    hue = hue,
    saturation = 0.72f + random.nextFloat() * 0.28f,
    value = 0.68f + random.nextFloat() * 0.32f,
)

private data class FireworkAnimation(
    val durationMillis: Int,
    val bursts: List<FireworkBurst>,
)

private data class FireworkBurst(
    val centerX: Float,
    val centerY: Float,
    val launchX: Float,
    val launchCurve: Float,
    val launchDelay: Float,
    val launchDuration: Float,
    val explosionDuration: Float,
    val flashColor: Color,
    val particles: List<FireworkParticle>,
)

private data class FireworkParticle(
    val angle: Float,
    val speed: Float,
    val radius: Float,
    val tailLength: Float,
    val phase: Float,
    val color: Color,
)

private const val DIRECT_FIREWORK_DURATION_MILLIS = 3_000
private const val DIRECT_FIREWORK_BURST_COUNT = 18
private const val LAUNCH_FIREWORK_BURST_COUNT = 20
