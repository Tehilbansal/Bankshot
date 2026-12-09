package com.example.game.physics

import com.example.game.model.AimPreview
import com.example.game.model.ArenaBounds
import com.example.game.model.BallState
import com.example.game.model.Bumper
import com.example.game.model.BumperKind
import com.example.game.model.FloatingPopup
import com.example.game.model.GamePhase
import com.example.game.model.GameWorldState
import com.example.game.model.LevelLayout
import com.example.game.model.LevelResult
import com.example.game.model.PhysicsEvent
import com.example.game.model.PhysicsEventType
import com.example.game.model.RailFlash
import com.example.game.model.SparkParticle
import com.example.game.model.TargetNode
import com.example.game.model.Vec2
import com.example.game.model.WallSegment
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Kotlin sub-stepped 2D arcade slingshot physics engine and trajectory raycaster.
 * Decoupled from Android Views/Compose so it can be unit-tested deterministically on the JVM.
 */
object PhysicsEngine {

    private const val SUB_STEPS = 4
    private const val MAX_TRAIL_POINTS = 26
    private const val MAX_BANK_MULTIPLIER = 8

    private const val COLOR_CYAN = 0xFF00F0FFL
    private const val COLOR_MAGENTA = 0xFFFF3B7FL
    private const val COLOR_AMBER = 0xFFFFC400L
    private const val COLOR_EMERALD = 0xFF00E676L
    private const val COLOR_VIOLET = 0xFFA855F7L

    data class StepOutput(
        val state: GameWorldState,
        val events: List<PhysicsEvent>
    )

    fun createInitialState(layout: LevelLayout): GameWorldState {
        return GameWorldState(
            layout = layout,
            ball = BallState(position = layout.launcherPos),
            bumpers = layout.bumpers,
            walls = layout.walls,
            targets = layout.targets,
            phase = GamePhase.AIMING,
            shotsRemaining = layout.maxShots,
            shotsUsed = 0,
            rawScore = 0
        )
    }

    /**
     * Converts a drag pullback vector (dragCurrent - dragOrigin) into an AimPreview
     * with predicted bounce reflections tailored to the level's Difficulty.
     */
    fun computeAimPreview(state: GameWorldState, pullVector: Vec2): AimPreview {
        if (state.phase != GamePhase.AIMING) return AimPreview()
        val rawLength = pullVector.length()
        if (rawLength < ArenaBounds.MIN_PULL_DISTANCE) {
            return AimPreview(
                active = true,
                pullVector = pullVector,
                powerFraction = 0f,
                isCancelledZone = true,
                trajectoryPoints = emptyList()
            )
        }
        val clampedLen = min(rawLength, ArenaBounds.MAX_PULL_DISTANCE)
        val clampedPull = pullVector.normalized() * clampedLen
        val power = ((clampedLen - ArenaBounds.MIN_PULL_DISTANCE) /
            (ArenaBounds.MAX_PULL_DISTANCE - ArenaBounds.MIN_PULL_DISTANCE)).coerceIn(0.08f, 1f)

        // Slingshot shoots opposite to the pullback vector
        val launchDir = (Vec2(-clampedPull.x, -clampedPull.y)).normalized()
        val points = traceTrajectory(
            origin = state.layout.launcherPos,
            direction = launchDir,
            ballRadius = state.ball.radius,
            bumpers = state.bumpers,
            walls = state.walls,
            maxBounces = state.layout.difficulty.maxPreviewBounces,
            maxLength = state.layout.difficulty.previewMaxLength * (0.45f + 0.55f * power)
        )

        return AimPreview(
            active = true,
            pullVector = clampedPull,
            powerFraction = power,
            isCancelledZone = false,
            trajectoryPoints = points
        )
    }

    fun launchBall(state: GameWorldState, pullVector: Vec2): StepOutput {
        if (state.phase != GamePhase.AIMING || state.shotsRemaining <= 0) {
            return StepOutput(state.copy(aimPreview = AimPreview()), emptyList())
        }
        val rawLength = pullVector.length()
        if (rawLength < ArenaBounds.MIN_PULL_DISTANCE) {
            return StepOutput(state.copy(aimPreview = AimPreview()), emptyList())
        }
        val clampedLen = min(rawLength, ArenaBounds.MAX_PULL_DISTANCE)
        val power = ((clampedLen - ArenaBounds.MIN_PULL_DISTANCE) /
            (ArenaBounds.MAX_PULL_DISTANCE - ArenaBounds.MIN_PULL_DISTANCE)).coerceIn(0.15f, 1f)
        val dir = Vec2(-pullVector.x, -pullVector.y).normalized()
        val speed = ArenaBounds.BASE_MAX_LAUNCH_SPEED *
            state.layout.difficulty.launchSpeedScale *
            (0.32f + 0.68f * power)

        val newBall = state.ball.copy(
            position = state.layout.launcherPos,
            velocity = dir * speed,
            inFlight = true,
            trail = listOf(state.layout.launcherPos),
            flightTimeSec = 0f
        )

        val nextState = state.copy(
            ball = newBall,
            aimPreview = AimPreview(),
            phase = GamePhase.IN_FLIGHT,
            shotsRemaining = state.shotsRemaining - 1,
            shotsUsed = state.shotsUsed + 1,
            currentShotBanks = 0,
            currentShotTargets = 0,
            particles = state.particles + spawnBurst(state.layout.launcherPos, COLOR_CYAN, 10, 260f)
        )
        return StepOutput(nextState, listOf(PhysicsEvent(PhysicsEventType.LAUNCH)))
    }

    /**
     * Advances the physics simulation, particles, flashes, and popups by [deltaSec].
     */
    fun step(state: GameWorldState, deltaSec: Float): StepOutput {
        val dt = deltaSec.coerceIn(0f, 0.045f)
        if (state.phase == GamePhase.PAUSED || state.phase == GamePhase.CLEARED || state.phase == GamePhase.FAILED) {
            return StepOutput(state, emptyList())
        }

        val events = mutableListOf<PhysicsEvent>()
        val elapsed = state.elapsedTime + dt

        // Decay visual effects
        val decayedParticles = state.particles.mapNotNull { p ->
            val rem = p.life - dt
            if (rem <= 0f) null
            else p.copy(
                position = p.position + p.velocity * dt,
                velocity = p.velocity * exp(-3.5f * dt),
                life = rem
            )
        }.toMutableList()

        val decayedPopups = state.popups.mapNotNull { pop ->
            val rem = pop.life - dt
            if (rem <= 0f) null
            else pop.copy(
                position = pop.position + Vec2(0f, -68f * dt),
                life = rem
            )
        }.toMutableList()

        val bumpers = state.bumpers.map {
            it.copy(hitFlash = max(0f, it.hitFlash - dt * 3.8f))
        }.toMutableList()

        val walls = state.walls.map {
            it.copy(hitFlash = max(0f, it.hitFlash - dt * 3.8f))
        }.toMutableList()

        var railFlash = RailFlash(
            left = max(0f, state.railFlash.left - dt * 3.8f),
            right = max(0f, state.railFlash.right - dt * 3.8f),
            top = max(0f, state.railFlash.top - dt * 3.8f),
            bottom = max(0f, state.railFlash.bottom - dt * 3.8f)
        )

        var screenShake = max(0f, state.screenShake - dt * 35f)
        var exitUnlockPulse = max(0f, state.exitUnlockPulse - dt * 1.4f)

        if (state.phase != GamePhase.IN_FLIGHT) {
            return StepOutput(
                state.copy(
                    bumpers = bumpers,
                    walls = walls,
                    particles = decayedParticles,
                    popups = decayedPopups,
                    railFlash = railFlash,
                    elapsedTime = elapsed,
                    screenShake = screenShake,
                    exitUnlockPulse = exitUnlockPulse
                ),
                events
            )
        }

        val targets = state.targets.toMutableList()
        var pos = state.ball.position
        var vel = state.ball.velocity
        val radius = state.ball.radius
        val difficulty = state.layout.difficulty

        var rawScore = state.rawScore
        var currentBanks = state.currentShotBanks
        var currentShotTargets = state.currentShotTargets
        var maxBankCombo = state.maxBankCombo
        var cleared = false

        val subDt = dt / SUB_STEPS.toFloat()
        val dampingFactor = exp(-difficulty.linearDampingPerSec * subDt)
        val maxAllowedSpeed = ArenaBounds.BASE_MAX_LAUNCH_SPEED * difficulty.launchSpeedScale * 1.38f

        for (stepIdx in 0 until SUB_STEPS) {
            if (cleared) break

            pos += vel * subDt
            vel *= dampingFactor

            // 1. Arena perimeter rail bounces
            if (pos.x - radius < ArenaBounds.LEFT) {
                pos = Vec2(ArenaBounds.LEFT + radius, pos.y)
                vel = Vec2(kotlin.math.abs(vel.x) * difficulty.wallRestitution, vel.y)
                currentBanks = min(MAX_BANK_MULTIPLIER, currentBanks + 1)
                maxBankCombo = max(maxBankCombo, currentBanks)
                railFlash = railFlash.copy(left = 1f)
                decayedParticles += spawnBurst(Vec2(ArenaBounds.LEFT, pos.y), COLOR_CYAN, 7, 220f)
                events += PhysicsEvent(PhysicsEventType.RAIL_BOUNCE, comboCount = currentBanks)
            } else if (pos.x + radius > ArenaBounds.RIGHT) {
                pos = Vec2(ArenaBounds.RIGHT - radius, pos.y)
                vel = Vec2(-kotlin.math.abs(vel.x) * difficulty.wallRestitution, vel.y)
                currentBanks = min(MAX_BANK_MULTIPLIER, currentBanks + 1)
                maxBankCombo = max(maxBankCombo, currentBanks)
                railFlash = railFlash.copy(right = 1f)
                decayedParticles += spawnBurst(Vec2(ArenaBounds.RIGHT, pos.y), COLOR_CYAN, 7, 220f)
                events += PhysicsEvent(PhysicsEventType.RAIL_BOUNCE, comboCount = currentBanks)
            }

            if (pos.y - radius < ArenaBounds.TOP) {
                pos = Vec2(pos.x, ArenaBounds.TOP + radius)
                vel = Vec2(vel.x, kotlin.math.abs(vel.y) * difficulty.wallRestitution)
                currentBanks = min(MAX_BANK_MULTIPLIER, currentBanks + 1)
                maxBankCombo = max(maxBankCombo, currentBanks)
                railFlash = railFlash.copy(top = 1f)
                decayedParticles += spawnBurst(Vec2(pos.x, ArenaBounds.TOP), COLOR_CYAN, 7, 220f)
                events += PhysicsEvent(PhysicsEventType.RAIL_BOUNCE, comboCount = currentBanks)
            } else if (pos.y + radius > ArenaBounds.BOTTOM) {
                pos = Vec2(pos.x, ArenaBounds.BOTTOM - radius)
                vel = Vec2(vel.x, -kotlin.math.abs(vel.y) * difficulty.wallRestitution)
                currentBanks = min(MAX_BANK_MULTIPLIER, currentBanks + 1)
                maxBankCombo = max(maxBankCombo, currentBanks)
                railFlash = railFlash.copy(bottom = 1f)
                decayedParticles += spawnBurst(Vec2(pos.x, ArenaBounds.BOTTOM), COLOR_CYAN, 7, 220f)
                events += PhysicsEvent(PhysicsEventType.RAIL_BOUNCE, comboCount = currentBanks)
            }

            // 2. Angled wall segment collisions (capsule distance)
            for (i in walls.indices) {
                val wall = walls[i]
                val ab = wall.end - wall.start
                val abLenSq = ab.lengthSquared()
                val t = if (abLenSq > 1e-4f) ((pos - wall.start).dot(ab) / abLenSq).coerceIn(0f, 1f) else 0f
                val closest = wall.start + ab * t
                val diff = pos - closest
                val dist = diff.length()
                val minDist = radius + wall.thickness * 0.5f
                if (dist < minDist) {
                    val normal = if (dist > 1e-4f) diff / dist else Vec2(-ab.y, ab.x).normalized()
                    pos = closest + normal * (minDist + 0.5f)
                    val vn = vel.dot(normal)
                    if (vn < 0f) {
                        vel = (vel - normal * (2f * vn)) * difficulty.wallRestitution
                        currentBanks = min(MAX_BANK_MULTIPLIER, currentBanks + 1)
                        maxBankCombo = max(maxBankCombo, currentBanks)
                        walls[i] = wall.copy(hitFlash = 1f)
                        screenShake = max(screenShake, 5f)
                        decayedParticles += spawnBurst(closest, COLOR_CYAN, 9, 260f)
                        events += PhysicsEvent(PhysicsEventType.WALL_BOUNCE, comboCount = currentBanks)
                    }
                }
            }

            // 3. Circular bumper collisions
            for (i in bumpers.indices) {
                val bumper = bumpers[i]
                val diff = pos - bumper.center
                val dist = diff.length()
                val minDist = radius + bumper.radius
                if (dist < minDist) {
                    val normal = if (dist > 1e-4f) diff / dist else Vec2(0f, -1f)
                    pos = bumper.center + normal * (minDist + 0.5f)
                    val vn = vel.dot(normal)
                    if (vn < 0f) {
                        val isBoost = bumper.kind == BumperKind.BOOST
                        val boost = if (isBoost) difficulty.bumperBoost * 1.18f else difficulty.bumperBoost
                        vel = (vel - normal * (2f * vn)) * boost
                        val speed = vel.length()
                        val minRebound = if (isBoost) 780f else 480f
                        if (speed < minRebound) {
                            vel = vel.normalized() * minRebound
                        } else if (speed > maxAllowedSpeed) {
                            vel = vel.normalized() * maxAllowedSpeed
                        }
                        val bankGain = if (isBoost) 2 else 1
                        currentBanks = min(MAX_BANK_MULTIPLIER, currentBanks + bankGain)
                        maxBankCombo = max(maxBankCombo, currentBanks)
                        val bumperPoints = (if (isBoost) 45 else 25) * currentBanks
                        rawScore += bumperPoints
                        bumpers[i] = bumper.copy(hitFlash = 1f)
                        screenShake = max(screenShake, if (isBoost) 12f else 7f)
                        val sparkColor = if (isBoost) COLOR_VIOLET else COLOR_MAGENTA
                        decayedParticles += spawnBurst(
                            bumper.center + normal * bumper.radius,
                            sparkColor,
                            if (isBoost) 16 else 11,
                            if (isBoost) 380f else 280f
                        )
                        if (currentBanks >= 2) {
                            decayedPopups += FloatingPopup(
                                position = bumper.center + Vec2(0f, -bumper.radius - 12f),
                                text = if (isBoost) "BOOST x$currentBanks!" else "BANK x$currentBanks",
                                life = 0.75f,
                                maxLife = 0.75f,
                                colorArgb = sparkColor
                            )
                        }
                        events += PhysicsEvent(
                            type = if (isBoost) PhysicsEventType.BOOST_BUMPER_HIT else PhysicsEventType.BUMPER_HIT,
                            comboCount = currentBanks,
                            pointsAwarded = bumperPoints
                        )
                    }
                }
            }

            // 4. Target pickups
            for (i in targets.indices) {
                val target = targets[i]
                if (!target.collected && pos.distanceTo(target.center) <= radius + target.radius) {
                    targets[i] = target.copy(collected = true)
                    currentShotTargets += 1
                    val bankMult = 1 + currentBanks
                    val chainBonus = (currentShotTargets - 1) * 60
                    val earned = 100 * bankMult + chainBonus
                    rawScore += earned
                    screenShake = max(screenShake, 6f)
                    decayedParticles += spawnBurst(target.center, COLOR_AMBER, 16, 330f)
                    val label = if (currentBanks > 0) "+$earned BANK x$bankMult!" else "+$earned"
                    decayedPopups += FloatingPopup(
                        position = target.center + Vec2(0f, -20f),
                        text = label,
                        life = 0.95f,
                        maxLife = 0.95f,
                        colorArgb = COLOR_AMBER
                    )
                    events += PhysicsEvent(
                        type = PhysicsEventType.TARGET_COLLECTED,
                        comboCount = currentBanks,
                        pointsAwarded = earned
                    )
                    if (targets.all { it.collected }) {
                        exitUnlockPulse = 1f
                        decayedParticles += spawnBurst(state.layout.exitPortal.center, COLOR_EMERALD, 22, 360f)
                        decayedPopups += FloatingPopup(
                            position = state.layout.exitPortal.center + Vec2(0f, 64f),
                            text = "EXIT OPEN!",
                            life = 1.15f,
                            maxLife = 1.15f,
                            colorArgb = COLOR_EMERALD
                        )
                        events += PhysicsEvent(PhysicsEventType.EXIT_UNLOCKED)
                    }
                }
            }

            // 5. Exit Portal magnetic capture once all targets are collected
            val allCollected = targets.all { it.collected }
            if (allCollected) {
                val portal = state.layout.exitPortal
                val toPortal = portal.center - pos
                val distToPortal = toPortal.length()
                if (distToPortal < difficulty.exitPullRadius && distToPortal > 1f) {
                    val pullStrength = (1f - distToPortal / difficulty.exitPullRadius) * 1900f
                    vel += toPortal.normalized() * (pullStrength * subDt)
                }
                if (distToPortal <= portal.radius + radius * 0.45f) {
                    cleared = true
                    pos = portal.center
                    vel = Vec2.ZERO
                    decayedParticles += spawnBurst(portal.center, COLOR_EMERALD, 32, 460f)
                }
            }
        }

        val newFlightTime = state.ball.flightTimeSec + dt
        val newTrail = (state.ball.trail + pos).takeLast(MAX_TRAIL_POINTS)

        if (cleared) {
            val unusedShotBonus = state.shotsRemaining * 220
            val bankFinishBonus = currentBanks * 50
            val totalRaw = rawScore + bankFinishBonus + unusedShotBonus
            val finalScore = (totalRaw * difficulty.scoreMultiplier).toInt()
            val stars = when {
                finalScore >= state.layout.threeStarScore || state.shotsUsed <= state.layout.parShots -> 3
                finalScore >= state.layout.twoStarScore || state.shotsUsed <= state.layout.parShots + 1 -> 2
                else -> 1
            }
            val result = LevelResult(
                cleared = true,
                levelNumber = state.layout.levelNumber,
                dailyDateKey = state.layout.dailyDateKey,
                difficulty = difficulty,
                targetAndBankScore = ((rawScore + bankFinishBonus) * difficulty.scoreMultiplier).toInt(),
                unusedShotBonus = (unusedShotBonus * difficulty.scoreMultiplier).toInt(),
                finalScore = finalScore,
                stars = stars,
                shotsUsed = state.shotsUsed,
                maxBankCombo = maxBankCombo,
                isNewBest = false
            )
            events += PhysicsEvent(PhysicsEventType.LEVEL_CLEARED, comboCount = maxBankCombo, pointsAwarded = finalScore)
            return StepOutput(
                state.copy(
                    ball = state.ball.copy(position = pos, velocity = Vec2.ZERO, inFlight = false, trail = newTrail),
                    bumpers = bumpers,
                    walls = walls,
                    targets = targets,
                    particles = decayedParticles,
                    popups = decayedPopups,
                    railFlash = railFlash,
                    phase = GamePhase.CLEARED,
                    rawScore = rawScore + bankFinishBonus,
                    currentShotBanks = currentBanks,
                    currentShotTargets = currentShotTargets,
                    maxBankCombo = maxBankCombo,
                    elapsedTime = elapsed,
                    screenShake = 14f,
                    exitUnlockPulse = exitUnlockPulse,
                    result = result
                ),
                events
            )
        }

        val stopped = vel.length() < ArenaBounds.STOP_SPEED || newFlightTime >= ArenaBounds.MAX_SHOT_DURATION_SEC
        if (stopped) {
            if (state.shotsRemaining <= 0) {
                val failResult = LevelResult(
                    cleared = false,
                    levelNumber = state.layout.levelNumber,
                    dailyDateKey = state.layout.dailyDateKey,
                    difficulty = difficulty,
                    targetAndBankScore = (rawScore * difficulty.scoreMultiplier).toInt(),
                    unusedShotBonus = 0,
                    finalScore = (rawScore * difficulty.scoreMultiplier).toInt(),
                    stars = 0,
                    shotsUsed = state.shotsUsed,
                    maxBankCombo = maxBankCombo,
                    isNewBest = false
                )
                events += PhysicsEvent(PhysicsEventType.LEVEL_FAILED)
                return StepOutput(
                    state.copy(
                        ball = state.ball.copy(position = pos, velocity = Vec2.ZERO, inFlight = false, trail = emptyList()),
                        bumpers = bumpers,
                        walls = walls,
                        targets = targets,
                        particles = decayedParticles,
                        popups = decayedPopups,
                        railFlash = railFlash,
                        phase = GamePhase.FAILED,
                        rawScore = rawScore,
                        currentShotBanks = currentBanks,
                        currentShotTargets = currentShotTargets,
                        maxBankCombo = maxBankCombo,
                        elapsedTime = elapsed,
                        screenShake = screenShake,
                        exitUnlockPulse = exitUnlockPulse,
                        result = failResult
                    ),
                    events
                )
            } else {
                // Return ball cleanly to launcher for the next slingshot pull
                return StepOutput(
                    state.copy(
                        ball = BallState(
                            position = state.layout.launcherPos,
                            velocity = Vec2.ZERO,
                            radius = radius,
                            inFlight = false,
                            trail = emptyList(),
                            flightTimeSec = 0f
                        ),
                        bumpers = bumpers,
                        walls = walls,
                        targets = targets,
                        particles = decayedParticles + spawnBurst(state.layout.launcherPos, COLOR_CYAN, 6, 150f),
                        popups = decayedPopups,
                        railFlash = railFlash,
                        phase = GamePhase.AIMING,
                        rawScore = rawScore,
                        currentShotBanks = 0,
                        currentShotTargets = 0,
                        maxBankCombo = maxBankCombo,
                        elapsedTime = elapsed,
                        screenShake = screenShake,
                        exitUnlockPulse = exitUnlockPulse
                    ),
                    events
                )
            }
        }

        return StepOutput(
            state.copy(
                ball = state.ball.copy(
                    position = pos,
                    velocity = vel,
                    inFlight = true,
                    trail = newTrail,
                    flightTimeSec = newFlightTime
                ),
                bumpers = bumpers,
                walls = walls,
                targets = targets,
                particles = decayedParticles,
                popups = decayedPopups,
                railFlash = railFlash,
                rawScore = rawScore,
                currentShotBanks = currentBanks,
                currentShotTargets = currentShotTargets,
                maxBankCombo = maxBankCombo,
                elapsedTime = elapsed,
                screenShake = screenShake,
                exitUnlockPulse = exitUnlockPulse
            ),
            events
        )
    }

    /**
     * Swept-circle preview raycaster matching the exact rail, wall, and bumper geometry.
     */
    private fun traceTrajectory(
        origin: Vec2,
        direction: Vec2,
        ballRadius: Float,
        bumpers: List<Bumper>,
        walls: List<WallSegment>,
        maxBounces: Int,
        maxLength: Float
    ): List<Vec2> {
        val points = mutableListOf(origin)
        var pos = origin
        var dir = direction.normalized()
        var remainingLen = maxLength
        var bouncesUsed = 0
        val stepSize = 10f

        while (remainingLen > 0f) {
            val march = min(stepSize, remainingLen)
            val next = pos + dir * march
            var bounced = false
            var hitNormal = Vec2.ZERO
            var hitPos = next

            // Rail check
            if (next.x - ballRadius <= ArenaBounds.LEFT) {
                hitPos = Vec2(ArenaBounds.LEFT + ballRadius, next.y)
                hitNormal = Vec2(1f, 0f)
                bounced = true
            } else if (next.x + ballRadius >= ArenaBounds.RIGHT) {
                hitPos = Vec2(ArenaBounds.RIGHT - ballRadius, next.y)
                hitNormal = Vec2(-1f, 0f)
                bounced = true
            } else if (next.y - ballRadius <= ArenaBounds.TOP) {
                hitPos = Vec2(next.x, ArenaBounds.TOP + ballRadius)
                hitNormal = Vec2(0f, 1f)
                bounced = true
            } else if (next.y + ballRadius >= ArenaBounds.BOTTOM) {
                hitPos = Vec2(next.x, ArenaBounds.BOTTOM - ballRadius)
                hitNormal = Vec2(0f, -1f)
                bounced = true
            }

            // Bumper check
            if (!bounced) {
                for (b in bumpers) {
                    val diff = next - b.center
                    val dist = diff.length()
                    val minDist = ballRadius + b.radius
                    if (dist < minDist) {
                        hitNormal = if (dist > 1e-4f) diff / dist else Vec2(0f, -1f)
                        hitPos = b.center + hitNormal * (minDist + 1f)
                        bounced = true
                        break
                    }
                }
            }

            // Wall check
            if (!bounced) {
                for (w in walls) {
                    val ab = w.end - w.start
                    val lenSq = ab.lengthSquared()
                    val t = if (lenSq > 1e-4f) ((next - w.start).dot(ab) / lenSq).coerceIn(0f, 1f) else 0f
                    val closest = w.start + ab * t
                    val diff = next - closest
                    val dist = diff.length()
                    val minDist = ballRadius + w.thickness * 0.5f
                    if (dist < minDist) {
                        hitNormal = if (dist > 1e-4f) diff / dist else Vec2(-ab.y, ab.x).normalized()
                        hitPos = closest + hitNormal * (minDist + 1f)
                        bounced = true
                        break
                    }
                }
            }

            remainingLen -= march
            if (bounced) {
                points.add(hitPos)
                if (bouncesUsed >= maxBounces) break
                val dn = dir.dot(hitNormal)
                dir = (dir - hitNormal * (2f * dn)).normalized()
                pos = hitPos + dir * 2f
                bouncesUsed += 1
            } else {
                pos = next
                if (points.last().distanceTo(pos) >= 24f) {
                    points.add(pos)
                }
            }
        }
        if (points.last().distanceTo(pos) > 4f) {
            points.add(pos)
        }
        return points
    }

    private fun spawnBurst(origin: Vec2, colorArgb: Long, count: Int, speed: Float): List<SparkParticle> {
        val list = ArrayList<SparkParticle>(count)
        for (i in 0 until count) {
            val angle = (2.0 * PI * i / count) + (i % 3) * 0.17
            val mag = speed * (0.45f + 0.55f * ((i * 37 % 10) / 10f))
            val life = 0.28f + (i % 4) * 0.08f
            list.add(
                SparkParticle(
                    position = origin,
                    velocity = Vec2((cos(angle) * mag).toFloat(), (sin(angle) * mag).toFloat()),
                    life = life,
                    maxLife = life,
                    colorArgb = colorArgb,
                    size = 4.5f + (i % 3) * 2f
                )
            )
        }
        return list
    }
}
