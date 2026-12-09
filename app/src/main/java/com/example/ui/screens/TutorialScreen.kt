package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVortex
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.VioletPulse
import kotlin.math.sin

private data class TutorialStepData(
    val badge: String,
    val title: String,
    val body: String,
    val accent: Color
)

@Composable
fun TutorialScreen(
    onFinish: () -> Unit
) {
    val steps = remember {
        listOf(
            TutorialStepData(
                badge = "STEP 1 / 4",
                title = "Pull Back & Aim",
                body = "Drag backward anywhere on the playfield to tension the slingshot. Release to launch the glowing orb—or slide back to center to cancel safely.",
                accent = ElectricCyan
            ),
            TutorialStepData(
                badge = "STEP 2 / 4",
                title = "Bank Off Rails & Bumpers",
                body = "Ricochet off neon rails, angled deflector walls, magenta bumpers, and violet Boost Bumpers to curve around obstacles and keep momentum high.",
                accent = NeonMagenta
            ),
            TutorialStepData(
                badge = "STEP 3 / 4",
                title = "Chain Bank Combos",
                body = "Every wall or bumper bounce builds your BANK xN multiplier! Collect golden diamond targets after banking for massive scores and 3-star clears.",
                accent = SolarAmber
            ),
            TutorialStepData(
                badge = "STEP 4 / 4",
                title = "Enter the Emerald Exit",
                body = "Collect every target on the court to unlock the spinning Emerald Vortex. Unused shots award huge bonus points and unlock the next endless sector!",
                accent = EmeraldVortex
            )
        )
    }

    var currentStep by remember { mutableIntStateOf(0) }
    val step = steps[currentStep]

    val infinite = rememberInfiniteTransition(label = "tutorial_anim")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tutorial_phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HOW TO PLAY",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.testTag("tutorial_skip_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_skip).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Animated Demo Canvas Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, step.accent.copy(alpha = 0.6f))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawTutorialDemo(stepIndex = currentStep, phase = animPhase)
                }
            }

            // Text Explanation Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text(
                    text = step.badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = step.accent
                )
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = step.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Step Dots & Buttons
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    steps.indices.forEach { idx ->
                        val active = idx == currentStep
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 28.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) step.accent else MaterialTheme.colorScheme.outline)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep -= 1 },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("tutorial_back_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(stringResource(R.string.action_back).uppercase())
                        }
                    }

                    Button(
                        onClick = {
                            if (currentStep < steps.lastIndex) currentStep += 1 else onFinish()
                        },
                        modifier = Modifier
                            .weight(if (currentStep > 0) 1.4f else 1f)
                            .height(52.dp)
                            .testTag("tutorial_next_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = step.accent,
                            contentColor = MidnightBg
                        )
                    ) {
                        Text(
                            text = if (currentStep < steps.lastIndex) {
                                stringResource(R.string.action_next).uppercase()
                            } else {
                                stringResource(R.string.action_done).uppercase()
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTutorialDemo(
    stepIndex: Int,
    phase: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    // Subtle border rails
    drawRect(
        color = ElectricCyan.copy(alpha = 0.25f),
        topLeft = Offset(18f, 18f),
        size = Size(w - 36f, h - 36f),
        style = Stroke(width = 4f)
    )

    when (stepIndex) {
        0 -> {
            // Pullback & dotted trajectory preview
            val anchor = Offset(cx, h * 0.68f)
            val pullAmt = (0.3f + 0.7f * sin(phase * Math.PI).toFloat()) * (h * 0.19f)
            val ballPos = Offset(anchor.x - pullAmt * 0.35f, anchor.y + pullAmt)
            val leftP = Offset(anchor.x - 36f, anchor.y)
            val rightP = Offset(anchor.x + 36f, anchor.y)

            drawCircle(ElectricCyan.copy(alpha = 0.3f), radius = 48f, center = anchor, style = Stroke(3f))
            drawLine(ElectricCyan, leftP, ballPos, strokeWidth = 6f, cap = StrokeCap.Round)
            drawLine(ElectricCyan, rightP, ballPos, strokeWidth = 6f, cap = StrokeCap.Round)

            // Dotted forward trajectory
            val aimEnd = Offset(anchor.x + pullAmt * 1.15f, h * 0.16f)
            for (i in 1..8) {
                val f = i / 9f
                val pt = Offset(
                    anchor.x + (aimEnd.x - anchor.x) * f,
                    anchor.y + (aimEnd.y - anchor.y) * f
                )
                drawCircle(ElectricCyan.copy(alpha = 1f - f * 0.6f), radius = 5f, center = pt)
            }
            drawCircle(ElectricCyan, radius = 18f, center = ballPos)
            drawCircle(IceWhite, radius = 9f, center = ballPos)
        }
        1 -> {
            // Ricochet off bumper & angled wall
            val p0 = Offset(w * 0.22f, h * 0.80f)
            val bumperCenter = Offset(w * 0.52f, h * 0.48f)
            val p1 = Offset(w * 0.44f, h * 0.56f)
            val p2 = Offset(w * 0.82f, h * 0.26f)

            drawCircle(NeonMagenta.copy(alpha = 0.25f), radius = 48f, center = bumperCenter)
            drawCircle(NeonMagenta, radius = 34f, center = bumperCenter, style = Stroke(6f))
            drawCircle(VioletPulse, radius = 14f, center = Offset(w * 0.78f, h * 0.72f), style = Stroke(4f))

            drawLine(ElectricCyan.copy(alpha = 0.45f), p0, p1, strokeWidth = 4f)
            drawLine(ElectricCyan.copy(alpha = 0.45f), p1, p2, strokeWidth = 4f)

            val ballPos = if (phase < 0.5f) {
                val t = phase * 2f
                Offset(p0.x + (p1.x - p0.x) * t, p0.y + (p1.y - p0.y) * t)
            } else {
                val t = (phase - 0.5f) * 2f
                Offset(p1.x + (p2.x - p1.x) * t, p1.y + (p2.y - p1.y) * t)
            }
            drawCircle(ElectricCyan, radius = 16f, center = ballPos)
            drawCircle(IceWhite, radius = 7f, center = ballPos)
        }
        2 -> {
            // Bank off left rail into chain of golden diamond targets
            val p0 = Offset(w * 0.52f, h * 0.82f)
            val bankPt = Offset(w * 0.14f, h * 0.54f)
            val t1 = Offset(w * 0.44f, h * 0.40f)
            val t2 = Offset(w * 0.74f, h * 0.26f)

            drawLine(ElectricCyan.copy(alpha = 0.5f), p0, bankPt, strokeWidth = 4f)
            drawLine(SolarAmber.copy(alpha = 0.6f), bankPt, t2, strokeWidth = 4f)

            listOf(t1, t2).forEachIndexed { idx, tc ->
                val hit = (idx == 0 && phase > 0.65f) || (idx == 1 && phase > 0.88f)
                if (!hit) {
                    rotate(degrees = phase * 180f, pivot = tc) {
                        val r = 22f
                        val path = Path().apply {
                            moveTo(tc.x, tc.y - r)
                            lineTo(tc.x + r * 0.8f, tc.y)
                            lineTo(tc.x, tc.y + r)
                            lineTo(tc.x - r * 0.8f, tc.y)
                            close()
                        }
                        drawPath(path, SolarAmber)
                    }
                } else {
                    drawCircle(SolarAmber.copy(alpha = 0.45f), radius = 34f, center = tc, style = Stroke(4f))
                }
            }

            val ballPos = if (phase < 0.45f) {
                val t = phase / 0.45f
                Offset(p0.x + (bankPt.x - p0.x) * t, p0.y + (bankPt.y - p0.y) * t)
            } else {
                val t = (phase - 0.45f) / 0.55f
                Offset(bankPt.x + (t2.x - bankPt.x) * t, bankPt.y + (t2.y - bankPt.y) * t)
            }
            drawCircle(ElectricCyan, radius = 15f, center = ballPos)
        }
        else -> {
            // Spinning emerald vortex pulling orb in
            val portal = Offset(cx, cy * 0.88f)
            val r = 46f
            drawCircle(EmeraldVortex.copy(alpha = 0.22f), radius = r * 1.9f, center = portal)
            rotate(degrees = phase * 360f, pivot = portal) {
                drawArc(
                    color = EmeraldVortex,
                    startAngle = 0f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(portal.x - r, portal.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )
            }
            rotate(degrees = -phase * 540f, pivot = portal) {
                drawArc(
                    color = IceWhite,
                    startAngle = 45f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(portal.x - r * 0.6f, portal.y - r * 0.6f),
                    size = Size(r * 1.2f, r * 1.2f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }
            val start = Offset(cx - w * 0.26f, h * 0.82f)
            val ballPos = Offset(
                start.x + (portal.x - start.x) * phase,
                start.y + (portal.y - start.y) * phase
            )
            val ballR = (16f * (1f - phase * 0.45f)).coerceAtLeast(6f)
            drawCircle(ElectricCyan, radius = ballR, center = ballPos)
        }
    }
}
