package eu.kanade.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.data.achievements.EggikuTitles
import eu.kanade.tachiyomi.data.notification.EggikuNotify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuBadgeMotion
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuRankMotion
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.rememberEggikuHaptics
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// KMK -->

/** Eggiku: big moments shown on screen while the app is open (a badge earned, a rank up) */
object EggikuCelebrations {
    sealed interface Event {
        data class Badge(val emoji: String, val name: String) : Event
        data class RankUp(val title: String) : Event

        /** A title earned: its key (to wear it), emoji, name and rarity colour */
        data class Title(val key: String, val emoji: String, val name: String, val color: Long) : Event
    }

    private val events = MutableSharedFlow<Event>(extraBufferCapacity = 4)
    val flow: SharedFlow<Event> = events.asSharedFlow()

    fun celebrate(event: Event) {
        events.tryEmit(event)
    }
}

/** Shows each celebration as it happens, in the look picked under Motion */
@Composable
fun EggikuCelebrationHost(modifier: Modifier = Modifier) {
    // Motion > Celebrations off: badges and rank ups only send their notification
    if (!LocalEggikuMotion.current.celebrate) return
    var current by remember { mutableStateOf<EggikuCelebrations.Event?>(null) }
    var done by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EggikuCelebrations.flow.collect { event ->
            EggikuNotify.playCelebration(context)
            val closed = CompletableDeferred<Unit>()
            done = closed
            current = event
            // Ends on its own, or early when Wear it / Later is tapped
            withTimeoutOrNull(event.millis()) { closed.await() }
            current = null
        }
    }
    current?.let { event ->
        EggikuCelebration(
            event = event,
            motion = LocalEggikuMotion.current,
            modifier = modifier,
            onClose = { done?.complete(Unit) },
        )
    }
}

/** A new title stays up longer so there's time to tap Wear it */
private fun EggikuCelebrations.Event.millis() =
    if (this is EggikuCelebrations.Event.Title) TITLE_MILLIS else CELEBRATION_MILLIS

/** One celebration, from start to finish. Also used by the customizer's preview buttons */
@Composable
fun EggikuCelebration(
    event: EggikuCelebrations.Event,
    motion: EggikuMotion,
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
) {
    val progress = remember(event) { Animatable(0f) }
    val card = remember(event) { Animatable(0f) }
    val haptics = rememberEggikuHaptics()
    val total = if (motion.still) 1 else motion.ms(event.millis().toInt() - 300).coerceAtLeast(1)
    LaunchedEffect(event) {
        haptics()
        launch { progress.animateTo(1f, tween(total, easing = LinearEasing)) }
        val stamp = event is EggikuCelebrations.Event.Badge && motion.badge == EggikuBadgeMotion.STAMP
        if (stamp && !motion.reduceMotion) {
            card.snapTo(STAMP_START)
            card.animateTo(1f, motion.spring(Spring.StiffnessMedium))
            haptics()
        } else {
            card.animateTo(1f, motion.spring(Spring.StiffnessMediumLow))
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.tertiary
    val third = MaterialTheme.colorScheme.secondary
    Box(modifier = modifier.fillMaxSize()) {
        if (!motion.reduceMotion && !motion.still) {
            Canvas(Modifier.fillMaxSize()) {
                val p = progress.value
                when (event) {
                    is EggikuCelebrations.Event.Badge -> when (motion.badge) {
                        EggikuBadgeMotion.CONFETTI -> drawConfetti(p, listOf(accent, second, third, Color.White))
                        EggikuBadgeMotion.SPOTLIGHT -> drawSpotlight(p)
                        EggikuBadgeMotion.STAMP -> drawStampDust(p, accent)
                    }
                    is EggikuCelebrations.Event.Title -> {
                        drawConfetti(p, listOf(Color(event.color), accent, second, Color.White))
                    }
                    is EggikuCelebrations.Event.RankUp -> when (motion.rank) {
                        EggikuRankMotion.BURST -> drawBurst(p, accent, second)
                        EggikuRankMotion.CRACK -> drawCrack(p, accent)
                    }
                }
            }
        }
        val (emoji, title, line) = when (event) {
            is EggikuCelebrations.Event.Badge -> {
                Triple(event.emoji, stringResource(KMR.strings.motion_badge_earned), event.name)
            }
            is EggikuCelebrations.Event.Title -> {
                Triple(event.emoji, stringResource(KMR.strings.titles_new), event.name)
            }
            is EggikuCelebrations.Event.RankUp -> {
                Triple("🐣", stringResource(KMR.strings.motion_rank_up), event.title)
            }
        }
        val stamped = event is EggikuCelebrations.Event.Badge && motion.badge == EggikuBadgeMotion.STAMP
        val tilt = if (stamped) -6f else 0f
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .align(if (event is EggikuCelebrations.Event.Badge) Alignment.TopCenter else Alignment.Center)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 24.dp, end = 24.dp)
                .widthIn(max = 360.dp)
                .graphicsLayer {
                    val c = card.value
                    val fade = if (progress.value > FADE_OUT_AT) (1f - progress.value) / (1f - FADE_OUT_AT) else 1f
                    alpha = (c.coerceIn(0f, 1f) * fade).coerceIn(0f, 1f)
                    scaleX = if (stamped) c else 0.85f + 0.15f * c
                    scaleY = scaleX
                    rotationZ = tilt * c.coerceIn(0f, 1f)
                },
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EggikuGlyph(
                    emoji = emoji,
                    size = 44.dp,
                    tint = (event as? EggikuCelebrations.Event.Title)?.let { Color(it.color) }
                        ?: MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = line,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (event is EggikuCelebrations.Event.Title) {
                    var worn by remember(event) { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                EggikuTitles.wornPref().set(event.key)
                                worn = true
                                onClose()
                            },
                            enabled = !worn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(event.color),
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text(stringResource(KMR.strings.titles_wear_it), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onClose) {
                            Text(stringResource(KMR.strings.titles_later))
                        }
                    }
                }
            }
        }
    }
}

private const val CELEBRATION_MILLIS = 2_800L
private const val TITLE_MILLIS = 8_000L
private const val FADE_OUT_AT = 0.82f
private const val STAMP_START = 2.6f

/** Bits of paper falling and spinning from the top */
private fun DrawScope.drawConfetti(p: Float, colors: List<Color>) {
    val random = Random(CONFETTI_SEED)
    repeat(CONFETTI_PIECES) {
        val startX = random.nextFloat() * size.width
        val drift = (random.nextFloat() - 0.5f) * size.width * 0.3f
        val speed = 0.7f + random.nextFloat() * 0.6f
        val delay = random.nextFloat() * 0.25f
        val t = ((p - delay) / (1f - delay)).coerceIn(0f, 1f)
        if (t <= 0f) return@repeat
        val y = -20f + t * speed * size.height * 1.1f
        val x = startX + drift * t + sin(t * 10f + it) * 18f
        val color = colors[it % colors.size]
        rotate(degrees = t * 720f * (if (it % 2 == 0) 1 else -1), pivot = Offset(x, y)) {
            drawRect(
                color = color.copy(alpha = (1f - t * 0.6f)),
                topLeft = Offset(x - 6f, y - 3f),
                size = Size(12f, 6f + (it % 3) * 3f),
            )
        }
    }
}

/** The screen dims and a spotlight sweeps across, then settles on the badge */
private fun DrawScope.drawSpotlight(p: Float) {
    val fade = if (p > FADE_OUT_AT) (1f - p) / (1f - FADE_OUT_AT) else (p / 0.15f).coerceAtMost(1f)
    val sweep = (p / 0.55f).coerceAtMost(1f)
    val centerX = size.width * (0.15f + 0.35f * sweep + 0.2f * sin(sweep * PI.toFloat()))
    val centerY = size.height * (0.12f + 0.06f * sweep) + 120f
    val radius = size.minDimension * (0.55f - 0.15f * sweep)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f * fade)),
            center = Offset(centerX, centerY),
            radius = radius,
        ),
    )
}

/** A puff of dust where the stamp lands */
private fun DrawScope.drawStampDust(p: Float, color: Color) {
    if (p < 0.08f) return
    val t = ((p - 0.08f) / 0.4f).coerceIn(0f, 1f)
    val center = Offset(size.width / 2, 140f + 56.dp.toPx())
    repeat(DUST_PUFFS) {
        val angle = it * (2 * PI / DUST_PUFFS).toFloat()
        val reach = 60f + t * 140f
        drawCircle(
            color = color.copy(alpha = 0.35f * (1f - t)),
            radius = 14f * (1f - t * 0.5f),
            center = center + Offset(cos(angle) * reach, sin(angle) * reach * 0.5f),
        )
    }
}

/** Rays and a ring bursting out from the middle */
private fun DrawScope.drawBurst(p: Float, color: Color, second: Color) {
    val center = Offset(size.width / 2, size.height / 2)
    val t = (p / 0.6f).coerceAtMost(1f)
    val fade = 1f - ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
    val long = size.maxDimension * 0.6f * t
    repeat(BURST_RAYS) {
        val angle = it * (2 * PI / BURST_RAYS).toFloat() + p
        val start = long * 0.35f
        drawLine(
            color = (if (it % 2 == 0) color else second).copy(alpha = 0.55f * fade),
            start = center + Offset(cos(angle) * start, sin(angle) * start),
            end = center + Offset(cos(angle) * long, sin(angle) * long),
            strokeWidth = 10f,
        )
    }
    drawCircle(color = color.copy(alpha = 0.4f * fade), radius = long * 0.8f, center = center, style = Stroke(6f))
}

/** An egg shakes, cracks and splits open */
private fun DrawScope.drawCrack(p: Float, color: Color) {
    val center = Offset(size.width / 2, size.height / 2 - 150f)
    val w = 150f
    val h = 190f
    val shake = if (p < 0.35f) sin(p * 90f) * 8f * (p / 0.35f) else 0f
    val split = ((p - 0.45f) / 0.25f).coerceIn(0f, 1f)
    val fade = 1f - ((p - 0.7f) / 0.3f).coerceIn(0f, 1f)
    val shell = Color(0xFFF7EEDC).copy(alpha = fade)
    // Top half lifts and tips over, bottom half drops a little
    translate(left = shake - split * 40f, top = -split * 90f) {
        rotate(degrees = -split * 35f, pivot = center) {
            drawArc(shell, 180f, 180f, true, Offset(center.x - w / 2, center.y - h / 2), Size(w, h * 0.9f))
        }
    }
    translate(left = shake + split * 20f, top = split * 30f) {
        drawArc(shell, 0f, 180f, true, Offset(center.x - w / 2, center.y - h / 2 + 10f), Size(w, h * 0.9f))
    }
    // The crack
    if (p > 0.25f) {
        val crack = Path().apply {
            moveTo(center.x - w / 2, center.y)
            var x = center.x - w / 2
            var up = true
            while (x < center.x + w / 2) {
                x += 22f
                lineTo(x, center.y + if (up) -14f else 8f)
                up = !up
            }
        }
        translate(left = shake) {
            drawPath(crack, color = color.copy(alpha = fade * (1f - split)), style = Stroke(5f))
        }
    }
}

private const val CONFETTI_SEED = 11
private const val CONFETTI_PIECES = 90
private const val DUST_PUFFS = 10
private const val BURST_RAYS = 18
// KMK <--
