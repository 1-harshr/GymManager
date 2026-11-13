package com.harsh.gymmanager.ui.screens.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import gymmanager.sharedui.generated.resources.Res
import gymmanager.sharedui.generated.resources.buddy_name
import gymmanager.sharedui.generated.resources.buddy_next_tip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.random.Random

/** How Kettu feels: [Cheer] keeps hopping, for a step that's done. */
enum class BuddyMood { Idle, Happy, Cheer }

/**
 * Kettu, the kettlebell who walks a new owner through setup: [message] in a speech bubble beside
 * it. Tapping it (or [onTap], when given) hops and usually brings up the next tip.
 */
@Composable
fun SetupBuddy(message: String, mood: BuddyMood, modifier: Modifier = Modifier, onTap: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }
    suspend fun jump(height: Float = 1f) {
        hop.animateTo(height, tween(160, easing = FastOutSlowInEasing))
        hop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    // A fresh tip gets a small hop, so the eye goes to it.
    LaunchedEffect(message) { jump(0.5f) }
    LaunchedEffect(mood) {
        if (mood == BuddyMood.Cheer) while (true) { jump(); delay(450) }
    }
    val tapLabel = stringResource(Res.string.buddy_next_tip)
    Row(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = tapLabel,
            role = Role.Button,
        ) {
            scope.launch { jump() }
            onTap?.invoke()
        },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
    ) {
        Kettu(mood, hop.value, Modifier.size(64.dp))
        SpeechBubble(message, Modifier.weight(1f, fill = false).padding(bottom = MyGymSpace.lg))
    }
}

/** Kettu on its own, hopping for joy: for the end of setup. */
@Composable
fun CheeringKettu(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val hop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            hop.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
            hop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            delay(500)
        }
    }
    Kettu(BuddyMood.Cheer, hop.value, modifier, size)
}

/** A bubble whose tail points left, at Kettu. The text cross-fades as tips change. */
@Composable
private fun SpeechBubble(message: String, modifier: Modifier = Modifier) {
    val colors = MyGymTheme.colors
    Surface(
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
        color = colors.surface,
        shadowElevation = 2.dp,
    ) {
        AnimatedContent(message, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }) { text ->
            Text(
                text,
                Modifier.padding(horizontal = MyGymSpace.md, vertical = 10.dp),
                style = MyGymTheme.typography.caption,
                color = colors.ink,
            )
        }
    }
}

/**
 * The character itself: a round kettlebell with a face. [hop] runs 0 (resting) to 1 (top of a
 * jump). It bobs gently, blinks now and then, and squints happily unless [mood] is [BuddyMood.Idle].
 */
@Composable
fun Kettu(mood: BuddyMood, hop: Float, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val colors = MyGymTheme.colors
    val bob by rememberInfiniteTransition().animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    val blink = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(2400, 4600))
            blink.animateTo(1f, tween(70))
            blink.animateTo(0f, tween(90))
        }
    }
    val name = stringResource(Res.string.buddy_name)
    val body = colors.accent
    val handle = colors.onAccentSoft
    val face = colors.onAccent
    val shadow = colors.ink.copy(alpha = 0.12f)
    Canvas(modifier.size(size).semantics { contentDescription = name }) {
        val w = this.size.width
        val lift = (bob * 0.03f + hop * 0.22f) * w
        // The shadow shrinks as Kettu leaves the ground.
        val shadowScale = 1f - hop * 0.45f
        drawOval(
            shadow,
            topLeft = Offset(w * (0.5f - 0.28f * shadowScale), w * 0.93f),
            size = Size(w * 0.56f * shadowScale, w * 0.06f),
        )
        translate(top = -lift) { drawKettlebell(w, body, handle, face, blink.value, mood != BuddyMood.Idle) }
    }
}

private fun DrawScope.drawKettlebell(w: Float, body: Color, handle: Color, face: Color, blink: Float, happy: Boolean) {
    val center = Offset(w * 0.5f, w * 0.6f)
    val radius = w * 0.34f
    // Handle: a thick rounded arch over the body.
    drawArc(
        handle,
        startAngle = 180f, sweepAngle = 180f, useCenter = false,
        topLeft = Offset(w * 0.27f, w * 0.1f), size = Size(w * 0.46f, w * 0.44f),
        style = Stroke(width = w * 0.09f, cap = StrokeCap.Round),
    )
    drawLine(handle, Offset(w * 0.27f, w * 0.32f), Offset(w * 0.3f, w * 0.42f), w * 0.09f, StrokeCap.Round)
    drawLine(handle, Offset(w * 0.73f, w * 0.32f), Offset(w * 0.7f, w * 0.42f), w * 0.09f, StrokeCap.Round)
    drawCircle(body, radius, center)
    // A soft shine, top left.
    drawOval(
        Color.White.copy(alpha = 0.22f),
        topLeft = Offset(center.x - radius * 0.7f, center.y - radius * 0.75f),
        size = Size(radius * 0.55f, radius * 0.35f),
    )
    val eyeY = center.y - radius * 0.08f
    val eyeDx = radius * 0.36f
    val eyeR = w * 0.045f
    for (x in listOf(center.x - eyeDx, center.x + eyeDx)) {
        if (happy) {
            // Happy eyes: little upturned arcs, ^ ^.
            drawArc(
                face, 200f, 140f, false,
                topLeft = Offset(x - eyeR * 1.3f, eyeY - eyeR), size = Size(eyeR * 2.6f, eyeR * 2.4f),
                style = Stroke(width = w * 0.035f, cap = StrokeCap.Round),
            )
        } else {
            val h = eyeR * 2.4f * (1f - blink * 0.85f)
            drawOval(face, topLeft = Offset(x - eyeR, eyeY - h / 2), size = Size(eyeR * 2, h))
        }
    }
    // Cheeks.
    for (x in listOf(center.x - radius * 0.6f, center.x + radius * 0.6f)) {
        drawCircle(Color.White.copy(alpha = 0.18f), w * 0.045f, Offset(x, center.y + radius * 0.18f))
    }
    // Smile, wider when happy.
    val smileW = radius * if (happy) 0.62f else 0.44f
    drawArc(
        face, 20f, 140f, false,
        topLeft = Offset(center.x - smileW / 2, center.y + radius * 0.02f),
        size = Size(smileW, radius * if (happy) 0.5f else 0.34f),
        style = Stroke(width = w * 0.035f, cap = StrokeCap.Round),
    )
}
