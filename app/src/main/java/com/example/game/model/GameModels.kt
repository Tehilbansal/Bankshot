package com.example.game.model

import kotlin.math.hypot

object ArenaBounds {
    const val WORLD_WIDTH = 1000f
    const val WORLD_HEIGHT = 1600f
    const val WALL_INSET = 38f
    const val LEFT = WALL_INSET
    const val RIGHT = WORLD_WIDTH - WALL_INSET
    const val TOP = WALL_INSET
    const val BOTTOM = WORLD_HEIGHT - WALL_INSET
    const val BALL_RADIUS = 23f
    const val MAX_PULL_DISTANCE = 230f
    const val MIN_PULL_DISTANCE = 28f
    const val BASE_MAX_LAUNCH_SPEED = 1780f
    const val STOP_SPEED = 52f
    const val MAX_SHOT_DURATION_SEC = 7.5f
}

data class Vec2(val x: Float, val y: Float) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(scalar: Float) = Vec2(x * scalar, y * scalar)
    operator fun div(scalar: Float) = Vec2(x / scalar, y / scalar)

    fun length(): Float = hypot(x, y)
    fun lengthSquared(): Float = x * x + y * y
    fun dot(other: Vec2): Float = x * other.x + y * other.y

    fun normalized(): Vec2 {
        val len = length()
        return if (len > 1e-5f) Vec2(x / len, y / len) else Vec2(0f, 0f)
    }

    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)

    companion object {
        val ZERO = Vec2(0f, 0f)
    }
}

enum class BumperKind {
    STANDARD,
    BOOST
}

data class Bumper(
    val id: Int,
    val center: Vec2,
    val radius: Float,
    val kind: BumperKind = BumperKind.STANDARD,
    val hitFlash: Float = 0f
)

data class WallSegment(
    val id: Int,
    val start: Vec2,
    val end: Vec2,
    val thickness: Float = 16f,
    val hitFlash: Float = 0f
)

data class TargetNode(
    val id: Int,
    val center: Vec2,
    val radius: Float,
    val collected: Boolean = false,
    val pulsePhase: Float = 0f
)

data class ExitPortal(
    val center: Vec2,
    val radius: Float = 44f
)

data class LevelLayout(
    val levelNumber: Int,
    val seed: Long,
    val title: String,
    val archetype: String,
    val difficulty: Difficulty,
    val launcherPos: Vec2,
    val exitPortal: ExitPortal,
    val bumpers: List<Bumper>,
    val walls: List<WallSegment>,
    val targets: List<TargetNode>,
    val parShots: Int,
    val maxShots: Int,
    val twoStarScore: Int,
    val threeStarScore: Int,
    val dailyDateKey: String? = null
) {
    val isDaily: Boolean get() = dailyDateKey != null
}

data class BallState(
    val position: Vec2,
    val velocity: Vec2 = Vec2.ZERO,
    val radius: Float = ArenaBounds.BALL_RADIUS,
    val inFlight: Boolean = false,
    val trail: List<Vec2> = emptyList(),
    val flightTimeSec: Float = 0f
)

data class SparkParticle(
    val position: Vec2,
    val velocity: Vec2,
    val life: Float,
    val maxLife: Float,
    val colorArgb: Long,
    val size: Float
)

data class FloatingPopup(
    val position: Vec2,
    val text: String,
    val life: Float,
    val maxLife: Float,
    val colorArgb: Long
)

data class RailFlash(
    val left: Float = 0f,
    val right: Float = 0f,
    val top: Float = 0f,
    val bottom: Float = 0f
)

enum class GamePhase {
    AIMING,
    IN_FLIGHT,
    PAUSED,
    CLEARED,
    FAILED
}

data class AimPreview(
    val active: Boolean = false,
    val pullVector: Vec2 = Vec2.ZERO,
    val powerFraction: Float = 0f,
    val isCancelledZone: Boolean = false,
    val trajectoryPoints: List<Vec2> = emptyList()
)

enum class PhysicsEventType {
    LAUNCH,
    RAIL_BOUNCE,
    WALL_BOUNCE,
    BUMPER_HIT,
    BOOST_BUMPER_HIT,
    TARGET_COLLECTED,
    EXIT_UNLOCKED,
    LEVEL_CLEARED,
    LEVEL_FAILED
}

data class PhysicsEvent(
    val type: PhysicsEventType,
    val comboCount: Int = 0,
    val pointsAwarded: Int = 0
)

data class LevelResult(
    val cleared: Boolean,
    val levelNumber: Int,
    val dailyDateKey: String?,
    val difficulty: Difficulty,
    val targetAndBankScore: Int,
    val unusedShotBonus: Int,
    val finalScore: Int,
    val stars: Int,
    val shotsUsed: Int,
    val maxBankCombo: Int,
    val isNewBest: Boolean
)

data class GameWorldState(
    val layout: LevelLayout,
    val ball: BallState,
    val bumpers: List<Bumper>,
    val walls: List<WallSegment>,
    val targets: List<TargetNode>,
    val particles: List<SparkParticle> = emptyList(),
    val popups: List<FloatingPopup> = emptyList(),
    val railFlash: RailFlash = RailFlash(),
    val aimPreview: AimPreview = AimPreview(),
    val phase: GamePhase = GamePhase.AIMING,
    val shotsRemaining: Int = layout.maxShots,
    val shotsUsed: Int = 0,
    val rawScore: Int = 0,
    val currentShotBanks: Int = 0,
    val currentShotTargets: Int = 0,
    val maxBankCombo: Int = 0,
    val elapsedTime: Float = 0f,
    val screenShake: Float = 0f,
    val exitUnlockPulse: Float = 0f,
    val result: LevelResult? = null
) {
    val remainingTargetsCount: Int get() = targets.count { !it.collected }
    val exitUnlocked: Boolean get() = remainingTargetsCount == 0
    val displayScore: Int get() = (rawScore * layout.difficulty.scoreMultiplier).toInt()
}
