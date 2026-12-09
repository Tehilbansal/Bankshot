package com.example.game.render

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import com.example.game.input.ArenaViewport
import com.example.game.model.ArenaBounds
import com.example.game.model.Bumper
import com.example.game.model.BumperKind
import com.example.game.model.GamePhase
import com.example.game.model.GameWorldState
import com.example.game.model.TargetNode
import com.example.game.model.Vec2
import com.example.game.model.WallSegment
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVortex
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MidnightBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.VioletPulse
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Canvas renderer for the Bankshot neon arcade table.
 * Strictly reads DrawScope.size dynamically for responsive layout across orientations & form factors.
 */
object BankshotRenderer {

    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val portalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    fun DrawScope.drawBankshotWorld(state: GameWorldState): ArenaViewport {
        val viewport = ArenaViewport.compute(size)
        val shakeOffset = if (state.screenShake > 0.2f) {
            val angle = state.elapsedTime * 58f
            val mag = viewport.worldLengthToPx(state.screenShake * 0.55f)
            Offset(cos(angle) * mag, sin(angle * 1.3f) * mag)
        } else {
            Offset.Zero
        }

        val shiftedViewport = viewport.copy(
            offsetX = viewport.offsetX + shakeOffset.x,
            offsetY = viewport.offsetY + shakeOffset.y
        )

        drawArenaBackdrop(shiftedViewport, state)
        drawExitPortal(shiftedViewport, state)
        drawLauncherPad(shiftedViewport, state)
        drawWalls(shiftedViewport, state.walls)
        drawBumpers(shiftedViewport, state.bumpers, state.elapsedTime)
        drawTargets(shiftedViewport, state.targets, state.elapsedTime)
        drawAimGuide(shiftedViewport, state)
        drawBallAndTrail(shiftedViewport, state)
        drawParticles(shiftedViewport, state)
        drawPopups(shiftedViewport, state)

        return viewport
    }

    private fun DrawScope.drawArenaBackdrop(vp: ArenaViewport, state: GameWorldState) {
        val topLeft = vp.worldToScreen(Vec2(ArenaBounds.LEFT, ArenaBounds.TOP))
        val innerSize = Size(
            vp.worldLengthToPx(ArenaBounds.RIGHT - ArenaBounds.LEFT),
            vp.worldLengthToPx(ArenaBounds.BOTTOM - ArenaBounds.TOP)
        )
        val cornerPx = vp.worldLengthToPx(24f)

        // Deep table surface with subtle radial spotlight
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF132042), MidnightSurface, MidnightBg),
                center = vp.worldToScreen(Vec2(500f, 760f)),
                radius = vp.worldLengthToPx(920f)
            ),
            topLeft = topLeft,
            size = innerSize,
            cornerRadius = CornerRadius(cornerPx, cornerPx)
        )

        // Subtle geometric arcade grid lines
        val gridColor = Color(0xFF1E2F5A).copy(alpha = 0.45f)
        val strokeThin = vp.worldLengthToPx(1.5f).coerceAtLeast(1f)
        var gx = 150f
        while (gx < ArenaBounds.RIGHT) {
            drawLine(
                color = gridColor,
                start = vp.worldToScreen(Vec2(gx, ArenaBounds.TOP + 12f)),
                end = vp.worldToScreen(Vec2(gx, ArenaBounds.BOTTOM - 12f)),
                strokeWidth = strokeThin
            )
            gx += 140f
        }
        var gy = 160f
        while (gy < ArenaBounds.BOTTOM) {
            drawLine(
                color = gridColor,
                start = vp.worldToScreen(Vec2(ArenaBounds.LEFT + 12f, gy)),
                end = vp.worldToScreen(Vec2(ArenaBounds.RIGHT - 12f, gy)),
                strokeWidth = strokeThin
            )
            gy += 140f
        }

        // Base perimeter neon frame
        drawRoundRect(
            color = MidnightBorder,
            topLeft = topLeft,
            size = innerSize,
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = vp.worldLengthToPx(5f).coerceAtLeast(2f))
        )

        // Individual glowing rails that flash brightly on bank bounce
        val railBaseWidth = vp.worldLengthToPx(6f).coerceAtLeast(2.5f)
        val rf = state.railFlash

        fun drawRail(a: Vec2, b: Vec2, flash: Float) {
            val alpha = (0.35f + 0.65f * flash).coerceIn(0f, 1f)
            if (flash > 0.05f) {
                drawLine(
                    color = ElectricCyan.copy(alpha = flash * 0.45f),
                    start = vp.worldToScreen(a),
                    end = vp.worldToScreen(b),
                    strokeWidth = railBaseWidth * 3.4f,
                    cap = StrokeCap.Round
                )
            }
            drawLine(
                color = ElectricCyan.copy(alpha = alpha),
                start = vp.worldToScreen(a),
                end = vp.worldToScreen(b),
                strokeWidth = railBaseWidth,
                cap = StrokeCap.Round
            )
        }

        val pad = 20f
        drawRail(Vec2(ArenaBounds.LEFT, ArenaBounds.TOP + pad), Vec2(ArenaBounds.LEFT, ArenaBounds.BOTTOM - pad), rf.left)
        drawRail(Vec2(ArenaBounds.RIGHT, ArenaBounds.TOP + pad), Vec2(ArenaBounds.RIGHT, ArenaBounds.BOTTOM - pad), rf.right)
        drawRail(Vec2(ArenaBounds.LEFT + pad, ArenaBounds.TOP), Vec2(ArenaBounds.RIGHT - pad, ArenaBounds.TOP), rf.top)
        drawRail(Vec2(ArenaBounds.LEFT + pad, ArenaBounds.BOTTOM), Vec2(ArenaBounds.RIGHT - pad, ArenaBounds.BOTTOM), rf.bottom)
    }

    private fun DrawScope.drawExitPortal(vp: ArenaViewport, state: GameWorldState) {
        val portal = state.layout.exitPortal
        val center = vp.worldToScreen(portal.center)
        val r = vp.worldLengthToPx(portal.radius)
        val unlocked = state.exitUnlocked
        val pulse = 0.5f + 0.5f * sin(state.elapsedTime * 5f)

        if (unlocked) {
            // Unlock shockwave ring
            if (state.exitUnlockPulse > 0.02f) {
                val expand = r * (1.2f + (1f - state.exitUnlockPulse) * 2.4f)
                drawCircle(
                    color = EmeraldVortex.copy(alpha = state.exitUnlockPulse * 0.7f),
                    radius = expand,
                    center = center,
                    style = Stroke(width = vp.worldLengthToPx(6f))
                )
            }
            // Magnetic pull aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        EmeraldVortex.copy(alpha = 0.48f),
                        EmeraldVortex.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r * (2.1f + 0.2f * pulse)
                ),
                radius = r * (2.1f + 0.2f * pulse),
                center = center
            )
            // Swirling concentric rings
            drawCircle(
                color = Color(0xFF03281A),
                radius = r,
                center = center
            )
            rotate(degrees = state.elapsedTime * 95f, pivot = center) {
                drawArc(
                    color = EmeraldVortex,
                    startAngle = 0f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = vp.worldLengthToPx(6f), cap = StrokeCap.Round)
                )
            }
            rotate(degrees = -state.elapsedTime * 145f, pivot = center) {
                drawArc(
                    color = IceWhite.copy(alpha = 0.9f),
                    startAngle = 40f,
                    sweepAngle = 190f,
                    useCenter = false,
                    topLeft = Offset(center.x - r * 0.62f, center.y - r * 0.62f),
                    size = Size(r * 1.24f, r * 1.24f),
                    style = Stroke(width = vp.worldLengthToPx(4f), cap = StrokeCap.Round)
                )
            }
            drawCircle(
                color = EmeraldVortex,
                radius = r * (0.24f + 0.08f * pulse),
                center = center
            )
        } else {
            // Locked portal showing remaining targets count
            drawCircle(
                color = Color(0xFF101933),
                radius = r,
                center = center
            )
            drawCircle(
                color = SolarAmber.copy(alpha = 0.45f),
                radius = r,
                center = center,
                style = Stroke(width = vp.worldLengthToPx(4.5f))
            )
            drawCircle(
                color = Color(0xFF283A63),
                radius = r * 0.66f,
                center = center,
                style = Stroke(width = vp.worldLengthToPx(2.5f))
            )
            drawIntoCanvas { canvas ->
                portalLabelPaint.color = android.graphics.Color.argb(220, 255, 196, 0)
                portalLabelPaint.textSize = vp.worldLengthToPx(28f)
                val rem = state.remainingTargetsCount
                val yOff = (portalLabelPaint.descent() + portalLabelPaint.ascent()) * 0.5f
                canvas.nativeCanvas.drawText("$rem", center.x, center.y - yOff, portalLabelPaint)
            }
        }
    }

    private fun DrawScope.drawLauncherPad(vp: ArenaViewport, state: GameWorldState) {
        val anchor = vp.worldToScreen(state.layout.launcherPos)
        val outerR = vp.worldLengthToPx(58f)
        val innerR = vp.worldLengthToPx(34f)
        val pulse = 0.5f + 0.5f * sin(state.elapsedTime * 3.5f)

        // Subtle launch zone circle
        drawCircle(
            color = ElectricCyan.copy(alpha = 0.08f + 0.05f * pulse),
            radius = outerR,
            center = anchor
        )
        drawCircle(
            color = ElectricCyan.copy(alpha = 0.35f),
            radius = outerR,
            center = anchor,
            style = Stroke(width = vp.worldLengthToPx(2.5f))
        )
        drawCircle(
            color = ElectricCyan.copy(alpha = 0.55f),
            radius = innerR,
            center = anchor,
            style = Stroke(width = vp.worldLengthToPx(2f))
        )

        // Slingshot prongs
        val prongSpread = vp.worldLengthToPx(36f)
        val leftProng = Offset(anchor.x - prongSpread, anchor.y)
        val rightProng = Offset(anchor.x + prongSpread, anchor.y)
        drawCircle(color = ElectricCyan, radius = vp.worldLengthToPx(6.5f), center = leftProng)
        drawCircle(color = ElectricCyan, radius = vp.worldLengthToPx(6.5f), center = rightProng)

        // Elastic slingshot bands when aiming
        val aim = state.aimPreview
        if (state.phase == GamePhase.AIMING && aim.active) {
            val pulledPos = vp.worldToScreen(state.layout.launcherPos + aim.pullVector * 0.42f)
            val bandColor = if (aim.isCancelledZone) Color(0xFF6B7E9E) else {
                Color(
                    red = 0f + aim.powerFraction * 1f,
                    green = 0.94f - aim.powerFraction * 0.45f,
                    blue = 1f - aim.powerFraction * 0.5f,
                    alpha = 0.9f
                )
            }
            val bandW = vp.worldLengthToPx(5f).coerceAtLeast(2.5f)
            drawLine(color = bandColor, start = leftProng, end = pulledPos, strokeWidth = bandW, cap = StrokeCap.Round)
            drawLine(color = bandColor, start = rightProng, end = pulledPos, strokeWidth = bandW, cap = StrokeCap.Round)

            // Power arc ring around launcher
            if (!aim.isCancelledZone) {
                drawArc(
                    color = bandColor,
                    startAngle = 180f,
                    sweepAngle = 180f * aim.powerFraction,
                    useCenter = false,
                    topLeft = Offset(anchor.x - outerR * 1.18f, anchor.y - outerR * 1.18f),
                    size = Size(outerR * 2.36f, outerR * 2.36f),
                    style = Stroke(width = vp.worldLengthToPx(5f), cap = StrokeCap.Round)
                )
            }
        }
    }

    private fun DrawScope.drawWalls(vp: ArenaViewport, walls: List<WallSegment>) {
        for (wall in walls) {
            val s = vp.worldToScreen(wall.start)
            val e = vp.worldToScreen(wall.end)
            val thickness = vp.worldLengthToPx(wall.thickness)
            val glowColor = if (wall.hitFlash > 0.05f) IceWhite else ElectricCyan

            // Outer bloom
            drawLine(
                color = glowColor.copy(alpha = 0.22f + 0.45f * wall.hitFlash),
                start = s,
                end = e,
                strokeWidth = thickness * 2.1f,
                cap = StrokeCap.Round
            )
            // Core solid rail
            drawLine(
                color = Color(0xFF1A2D58),
                start = s,
                end = e,
                strokeWidth = thickness,
                cap = StrokeCap.Round
            )
            // Bright edge highlight
            drawLine(
                color = glowColor.copy(alpha = 0.85f + 0.15f * wall.hitFlash),
                start = s,
                end = e,
                strokeWidth = thickness * 0.42f,
                cap = StrokeCap.Round
            )
        }
    }

    private fun DrawScope.drawBumpers(vp: ArenaViewport, bumpers: List<Bumper>, elapsed: Float) {
        for (b in bumpers) {
            val center = vp.worldToScreen(b.center)
            val r = vp.worldLengthToPx(b.radius * (1f + b.hitFlash * 0.14f))
            val isBoost = b.kind == BumperKind.BOOST
            val primary = if (isBoost) VioletPulse else NeonMagenta
            val accent = if (isBoost) SolarAmber else IceWhite

            // Impact ripple shockwave
            if (b.hitFlash > 0.05f) {
                drawCircle(
                    color = primary.copy(alpha = b.hitFlash * 0.65f),
                    radius = r * (1.15f + (1f - b.hitFlash) * 0.85f),
                    center = center,
                    style = Stroke(width = vp.worldLengthToPx(5f))
                )
            }

            // Ambient bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.42f + 0.35f * b.hitFlash), Color.Transparent),
                    center = center,
                    radius = r * 1.65f
                ),
                radius = r * 1.65f,
                center = center
            )

            // Body fill
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (b.hitFlash > 0.2f) accent else primary.copy(alpha = 0.85f),
                        Color(0xFF1B1033)
                    ),
                    center = Offset(center.x - r * 0.25f, center.y - r * 0.25f),
                    radius = r * 1.2f
                ),
                radius = r,
                center = center
            )

            // Neon outer ring
            drawCircle(
                color = if (b.hitFlash > 0.25f) IceWhite else primary,
                radius = r,
                center = center,
                style = Stroke(width = vp.worldLengthToPx(5f).coerceAtLeast(2f))
            )

            // Inner ring / Boost star chevron
            if (isBoost) {
                val innerR = r * (0.48f + 0.08f * sin(elapsed * 7f))
                drawCircle(
                    color = SolarAmber,
                    radius = innerR,
                    center = center,
                    style = Stroke(width = vp.worldLengthToPx(4f))
                )
                drawCircle(color = SolarAmber, radius = r * 0.18f, center = center)
            } else {
                drawCircle(
                    color = IceWhite.copy(alpha = 0.55f),
                    radius = r * 0.45f,
                    center = center,
                    style = Stroke(width = vp.worldLengthToPx(2.8f))
                )
            }
        }
    }

    private fun DrawScope.drawTargets(vp: ArenaViewport, targets: List<TargetNode>, elapsed: Float) {
        for (t in targets) {
            if (t.collected) continue
            val center = vp.worldToScreen(t.center)
            val pulse = 1f + 0.08f * sin(elapsed * 5.2f + t.pulsePhase)
            val r = vp.worldLengthToPx(t.radius * pulse)

            // Golden halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SolarAmber.copy(alpha = 0.42f), Color.Transparent),
                    center = center,
                    radius = r * 1.85f
                ),
                radius = r * 1.85f,
                center = center
            )

            // Rotating diamond prism
            val angleDeg = (elapsed * 55f + t.pulsePhase * 45f) % 360f
            rotate(degrees = angleDeg, pivot = center) {
                val path = Path().apply {
                    moveTo(center.x, center.y - r)
                    lineTo(center.x + r * 0.82f, center.y)
                    lineTo(center.x, center.y + r)
                    lineTo(center.x - r * 0.82f, center.y)
                    close()
                }
                drawPath(path = path, color = SolarAmber)
                drawPath(
                    path = path,
                    color = IceWhite,
                    style = Stroke(width = vp.worldLengthToPx(3f).coerceAtLeast(1.5f))
                )
            }

            // Inner core sparkle
            drawCircle(color = IceWhite, radius = r * 0.25f, center = center)
        }
    }

    private fun DrawScope.drawAimGuide(vp: ArenaViewport, state: GameWorldState) {
        val aim = state.aimPreview
        if (state.phase != GamePhase.AIMING || !aim.active || aim.isCancelledZone) return
        val pts = aim.trajectoryPoints
        if (pts.size < 2) return

        val totalPts = pts.size
        for (i in 0 until totalPts - 1) {
            val a = vp.worldToScreen(pts[i])
            val b = vp.worldToScreen(pts[i + 1])
            val frac = 1f - (i.toFloat() / totalPts.toFloat())
            val alpha = (0.18f + 0.72f * frac).coerceIn(0.15f, 0.9f)
            if (i % 2 == 0) {
                drawLine(
                    color = ElectricCyan.copy(alpha = alpha),
                    start = a,
                    end = b,
                    strokeWidth = vp.worldLengthToPx(4.5f).coerceAtLeast(2f),
                    cap = StrokeCap.Round
                )
            } else {
                drawCircle(
                    color = ElectricCyan.copy(alpha = alpha * 0.85f),
                    radius = vp.worldLengthToPx(4.2f).coerceAtLeast(2f),
                    center = a
                )
            }
        }
    }

    private fun DrawScope.drawBallAndTrail(vp: ArenaViewport, state: GameWorldState) {
        val ball = state.ball
        val ballR = vp.worldLengthToPx(ball.radius)

        // Luminous light ribbon trail
        val trail = ball.trail
        if (trail.size >= 2) {
            for (i in 0 until trail.size - 1) {
                val frac = (i + 1).toFloat() / trail.size.toFloat()
                val p1 = vp.worldToScreen(trail[i])
                val p2 = vp.worldToScreen(trail[i + 1])
                drawLine(
                    color = ElectricCyan.copy(alpha = frac * 0.55f),
                    start = p1,
                    end = p2,
                    strokeWidth = ballR * 1.45f * frac,
                    cap = StrokeCap.Round
                )
            }
        }

        // Visual pullback offset while aiming
        val drawWorldPos = if (state.phase == GamePhase.AIMING && state.aimPreview.active) {
            state.layout.launcherPos + state.aimPreview.pullVector * 0.42f
        } else {
            ball.position
        }
        val center = vp.worldToScreen(drawWorldPos)

        // Outer neon aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ElectricCyan.copy(alpha = 0.65f),
                    ElectricCyan.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = center,
                radius = ballR * 2.4f
            ),
            radius = ballR * 2.4f,
            center = center
        )

        // Glowing orb core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(IceWhite, ElectricCyan, Color(0xFF007EA7)),
                center = Offset(center.x - ballR * 0.25f, center.y - ballR * 0.25f),
                radius = ballR * 1.25f
            ),
            radius = ballR,
            center = center
        )
        drawCircle(
            color = IceWhite.copy(alpha = 0.85f),
            radius = ballR,
            center = center,
            style = Stroke(width = vp.worldLengthToPx(2.5f).coerceAtLeast(1.5f))
        )
    }

    private fun DrawScope.drawParticles(vp: ArenaViewport, state: GameWorldState) {
        for (p in state.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val center = vp.worldToScreen(p.position)
            val radius = vp.worldLengthToPx(p.size * alpha).coerceAtLeast(1.2f)
            drawCircle(
                color = Color(p.colorArgb).copy(alpha = alpha),
                radius = radius,
                center = center
            )
        }
    }

    private fun DrawScope.drawPopups(vp: ArenaViewport, state: GameWorldState) {
        if (state.popups.isEmpty()) return
        drawIntoCanvas { canvas ->
            for (pop in state.popups) {
                val alpha = ((pop.life / pop.maxLife) * 255f).toInt().coerceIn(0, 255)
                val screenPos = vp.worldToScreen(pop.position)
                val baseColor = pop.colorArgb.toInt()
                val r = android.graphics.Color.red(baseColor)
                val g = android.graphics.Color.green(baseColor)
                val b = android.graphics.Color.blue(baseColor)
                popupPaint.textSize = vp.worldLengthToPx(26f).coerceAtLeast(18f)
                popupPaint.color = android.graphics.Color.argb(alpha, 5, 10, 24)
                canvas.nativeCanvas.drawText(pop.text, screenPos.x + 2f, screenPos.y + 2f, popupPaint)
                popupPaint.color = android.graphics.Color.argb(alpha, r, g, b)
                canvas.nativeCanvas.drawText(pop.text, screenPos.x, screenPos.y, popupPaint)
            }
        }
    }
}
