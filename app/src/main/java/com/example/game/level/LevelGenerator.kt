package com.example.game.level

import com.example.game.model.ArenaBounds
import com.example.game.model.Bumper
import com.example.game.model.BumperKind
import com.example.game.model.Difficulty
import com.example.game.model.ExitPortal
import com.example.game.model.LevelLayout
import com.example.game.model.TargetNode
import com.example.game.model.Vec2
import com.example.game.model.WallSegment
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Deterministic level generator supporting:
 * - Curated vertical-slice levels 1..5 to introduce mechanics progressively
 * - Endless procedural levels 6..infinity with increasing yet fair difficulty
 * - Daily Challenge layouts seeded deterministically from the calendar date
 */
object LevelGenerator {

    private const val ENDLESS_NAMESPACE_SALT = 0xBA4C_5407_1337L
    private const val DAILY_NAMESPACE_SALT = 0xDA11_7B0A_9901L

    private val ARCHETYPES = listOf(
        "Symmetric Pinball",
        "Zigzag Deflectors",
        "Diamond Chamber",
        "Twin Corridors",
        "Ricochet Vault"
    )

    fun todayDateKey(): String {
        return LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    fun generateEndlessLevel(levelNumber: Int, difficulty: Difficulty): LevelLayout {
        val safeLevel = max(1, levelNumber)
        val seed = DeterministicRandom.hashSeed(
            ENDLESS_NAMESPACE_SALT,
            safeLevel.toLong(),
            difficulty.seedSalt
        )
        return when (safeLevel) {
            1 -> buildCuratedLevel1(seed, difficulty)
            2 -> buildCuratedLevel2(seed, difficulty)
            3 -> buildCuratedLevel3(seed, difficulty)
            4 -> buildCuratedLevel4(seed, difficulty)
            5 -> buildCuratedLevel5(seed, difficulty)
            else -> buildProceduralLevel(
                levelNumber = safeLevel,
                seed = seed,
                difficulty = difficulty,
                dailyDateKey = null
            )
        }
    }

    fun generateDailyChallenge(dateKey: String, difficulty: Difficulty): LevelLayout {
        val dateNumeric = dateKey.replace("-", "").toLongOrNull() ?: dateKey.hashCode().toLong()
        val seed = DeterministicRandom.hashSeed(
            DAILY_NAMESPACE_SALT,
            dateNumeric,
            difficulty.seedSalt
        )
        // Daily challenges play at an exciting mid-tier intensity (equivalent to level 12..24)
        val rng = DeterministicRandom(seed)
        val syntheticTierLevel = rng.nextInt(12, 24)
        return buildProceduralLevel(
            levelNumber = syntheticTierLevel,
            seed = seed,
            difficulty = difficulty,
            dailyDateKey = dateKey
        ).copy(
            levelNumber = 0,
            title = "Daily Bankshot"
        )
    }

    // -------------------------------------------------------------------------
    // Curated Vertical Slice: Levels 1 - 5
    // -------------------------------------------------------------------------

    private fun buildCuratedLevel1(seed: Long, difficulty: Difficulty): LevelLayout {
        val targetR = 30f * difficulty.targetRadiusScale
        val targets = listOf(
            TargetNode(1, Vec2(280f, 820f), targetR, pulsePhase = 0f),
            TargetNode(2, Vec2(500f, 520f), targetR, pulsePhase = 1.4f)
        )
        val bumpers = listOf(
            Bumper(1, Vec2(630f, 760f), radius = 48f, kind = BumperKind.STANDARD)
        )
        val maxShots = max(3, 5 + difficulty.extraShots)
        return createLayout(
            levelNumber = 1,
            seed = seed,
            title = "First Bank",
            archetype = "Intro Court",
            difficulty = difficulty,
            launcherPos = Vec2(500f, 1340f),
            exitPos = Vec2(500f, 230f),
            bumpers = bumpers,
            walls = emptyList(),
            targets = targets,
            parShots = 2,
            maxShots = maxShots
        )
    }

    private fun buildCuratedLevel2(seed: Long, difficulty: Difficulty): LevelLayout {
        val targetR = 29f * difficulty.targetRadiusScale
        val targets = listOf(
            TargetNode(1, Vec2(250f, 650f), targetR, pulsePhase = 0.0f),
            TargetNode(2, Vec2(750f, 650f), targetR, pulsePhase = 1.1f),
            TargetNode(3, Vec2(500f, 440f), targetR, pulsePhase = 2.2f)
        )
        val bumpers = listOf(
            Bumper(1, Vec2(370f, 860f), radius = 46f, kind = BumperKind.STANDARD),
            Bumper(2, Vec2(630f, 860f), radius = 46f, kind = BumperKind.STANDARD)
        )
        val maxShots = max(3, 5 + difficulty.extraShots)
        return createLayout(
            levelNumber = 2,
            seed = seed,
            title = "Twin Ricochet",
            archetype = "Symmetric Pinball",
            difficulty = difficulty,
            launcherPos = Vec2(500f, 1350f),
            exitPos = Vec2(500f, 220f),
            bumpers = bumpers,
            walls = emptyList(),
            targets = targets,
            parShots = 2,
            maxShots = maxShots
        )
    }

    private fun buildCuratedLevel3(seed: Long, difficulty: Difficulty): LevelLayout {
        val targetR = 28f * difficulty.targetRadiusScale
        val walls = listOf(
            WallSegment(1, Vec2(160f, 920f), Vec2(350f, 770f)),
            WallSegment(2, Vec2(840f, 610f), Vec2(650f, 460f))
        )
        val bumpers = listOf(
            Bumper(1, Vec2(500f, 700f), radius = 44f, kind = BumperKind.STANDARD)
        )
        val targets = listOf(
            TargetNode(1, Vec2(740f, 840f), targetR, pulsePhase = 0.3f),
            TargetNode(2, Vec2(280f, 540f), targetR, pulsePhase = 1.6f),
            TargetNode(3, Vec2(500f, 380f), targetR, pulsePhase = 2.8f)
        )
        val maxShots = max(3, 6 + difficulty.extraShots)
        return createLayout(
            levelNumber = 3,
            seed = seed,
            title = "Angled Rail",
            archetype = "Zigzag Deflectors",
            difficulty = difficulty,
            launcherPos = Vec2(500f, 1350f),
            exitPos = Vec2(500f, 210f),
            bumpers = bumpers,
            walls = walls,
            targets = targets,
            parShots = 2,
            maxShots = maxShots
        )
    }

    private fun buildCuratedLevel4(seed: Long, difficulty: Difficulty): LevelLayout {
        val targetR = 28f * difficulty.targetRadiusScale
        val bumpers = listOf(
            Bumper(1, Vec2(500f, 820f), radius = 50f, kind = BumperKind.BOOST),
            Bumper(2, Vec2(250f, 520f), radius = 42f, kind = BumperKind.STANDARD),
            Bumper(3, Vec2(750f, 520f), radius = 42f, kind = BumperKind.STANDARD)
        )
        val walls = listOf(
            WallSegment(1, Vec2(150f, 1020f), Vec2(290f, 900f)),
            WallSegment(2, Vec2(850f, 1020f), Vec2(710f, 900f))
        )
        val targets = listOf(
            TargetNode(1, Vec2(230f, 770f), targetR, pulsePhase = 0.0f),
            TargetNode(2, Vec2(770f, 770f), targetR, pulsePhase = 0.8f),
            TargetNode(3, Vec2(380f, 380f), targetR, pulsePhase = 1.6f),
            TargetNode(4, Vec2(620f, 380f), targetR, pulsePhase = 2.4f)
        )
        val maxShots = max(3, 6 + difficulty.extraShots)
        return createLayout(
            levelNumber = 4,
            seed = seed,
            title = "Hyper Boost",
            archetype = "Twin Corridors",
            difficulty = difficulty,
            launcherPos = Vec2(500f, 1350f),
            exitPos = Vec2(500f, 200f),
            bumpers = bumpers,
            walls = walls,
            targets = targets,
            parShots = 3,
            maxShots = maxShots
        )
    }

    private fun buildCuratedLevel5(seed: Long, difficulty: Difficulty): LevelLayout {
        val targetR = 27f * difficulty.targetRadiusScale
        val bumpers = listOf(
            Bumper(1, Vec2(500f, 940f), radius = 44f, kind = BumperKind.STANDARD),
            Bumper(2, Vec2(310f, 700f), radius = 44f, kind = BumperKind.BOOST),
            Bumper(3, Vec2(690f, 700f), radius = 44f, kind = BumperKind.BOOST),
            Bumper(4, Vec2(500f, 470f), radius = 44f, kind = BumperKind.STANDARD)
        )
        val walls = listOf(
            WallSegment(1, Vec2(140f, 430f), Vec2(310f, 310f)),
            WallSegment(2, Vec2(860f, 430f), Vec2(690f, 310f))
        )
        val targets = listOf(
            TargetNode(1, Vec2(500f, 700f), targetR, pulsePhase = 0.0f),
            TargetNode(2, Vec2(190f, 700f), targetR, pulsePhase = 1.0f),
            TargetNode(3, Vec2(810f, 700f), targetR, pulsePhase = 2.0f),
            TargetNode(4, Vec2(500f, 320f), targetR, pulsePhase = 3.0f)
        )
        val maxShots = max(3, 6 + difficulty.extraShots)
        return createLayout(
            levelNumber = 5,
            seed = seed,
            title = "Diamond Vault",
            archetype = "Diamond Chamber",
            difficulty = difficulty,
            launcherPos = Vec2(500f, 1350f),
            exitPos = Vec2(500f, 195f),
            bumpers = bumpers,
            walls = walls,
            targets = targets,
            parShots = 3,
            maxShots = maxShots
        )
    }

    // -------------------------------------------------------------------------
    // Endless Deterministic Seeded Procedural Generator (Level 6..infinity)
    // -------------------------------------------------------------------------

    private fun buildProceduralLevel(
        levelNumber: Int,
        seed: Long,
        difficulty: Difficulty,
        dailyDateKey: String?
    ): LevelLayout {
        val rng = DeterministicRandom(seed)
        val tier = min(10, (levelNumber - 1) / 4) // Smooth progression curve capped for playability
        val archetypeIndex = rng.nextInt(ARCHETYPES.size)
        val archetype = ARCHETYPES[archetypeIndex]

        val launcherX = when (difficulty) {
            Difficulty.CHILL -> 500f
            Difficulty.STANDARD -> rng.nextFloat(420f, 580f)
            Difficulty.EXPERT -> rng.nextFloat(340f, 660f)
        }
        val launcherPos = Vec2(launcherX, 1350f)

        val exitX = when (archetypeIndex) {
            0, 2 -> 500f
            else -> rng.nextFloat(240f, 760f)
        }
        val exitY = rng.nextFloat(185f, 285f)
        val exitPos = Vec2(exitX, exitY)

        val bumpers = mutableListOf<Bumper>()
        val walls = mutableListOf<WallSegment>()
        val targets = mutableListOf<TargetNode>()

        var nextBumperId = 1
        var nextWallId = 1
        var nextTargetId = 1

        val desiredWallCount = when {
            tier <= 1 -> rng.nextInt(1, 2)
            tier <= 4 -> rng.nextInt(2, 3)
            else -> rng.nextInt(2, 4)
        }
        val desiredBumperCount = min(7, 3 + tier / 2 + if (difficulty == Difficulty.EXPERT) 1 else 0)
        val desiredTargetCount = min(6, 3 + (tier + 1) / 3)
        val boostChance = (0.22f + tier * 0.04f).coerceAtMost(0.55f)
        val targetRadius = (28f - min(4f, tier * 0.35f)) * difficulty.targetRadiusScale

        // Helper: ensure every placed obstacle leaves navigable corridors for the ball
        fun isClearForWall(start: Vec2, end: Vec2): Boolean {
            if (distancePointToSegment(launcherPos, start, end) < 250f) return false
            if (distancePointToSegment(exitPos, start, end) < 150f) return false
            for (existing in walls) {
                if (segmentsTooClose(start, end, existing.start, existing.end, 115f)) return false
            }
            return true
        }

        fun isClearForBumper(center: Vec2, radius: Float): Boolean {
            if (center.x - radius < ArenaBounds.LEFT + 55f || center.x + radius > ArenaBounds.RIGHT - 55f) return false
            if (center.y - radius < ArenaBounds.TOP + 115f || center.y + radius > 1135f) return false
            if (center.distanceTo(launcherPos) < radius + 225f) return false
            if (center.distanceTo(exitPos) < radius + 135f) return false
            for (b in bumpers) {
                if (center.distanceTo(b.center) < radius + b.radius + 95f) return false
            }
            for (w in walls) {
                if (distancePointToSegment(center, w.start, w.end) < radius + w.thickness + 82f) return false
            }
            return true
        }

        fun isClearForTarget(center: Vec2, radius: Float): Boolean {
            if (center.x - radius < ArenaBounds.LEFT + 52f || center.x + radius > ArenaBounds.RIGHT - 52f) return false
            if (center.y - radius < ArenaBounds.TOP + 90f || center.y + radius > 1150f) return false
            if (center.distanceTo(launcherPos) < 230f) return false
            if (center.distanceTo(exitPos) < radius + 82f) return false
            for (b in bumpers) {
                if (center.distanceTo(b.center) < radius + b.radius + 44f) return false
            }
            for (w in walls) {
                if (distancePointToSegment(center, w.start, w.end) < radius + w.thickness + 42f) return false
            }
            for (t in targets) {
                if (center.distanceTo(t.center) < radius + t.radius + 70f) return false
            }
            return true
        }

        // 1. Place Archetype Walls
        when (archetypeIndex) {
            0, 2 -> {
                // Symmetric angled deflectors
                val pairs = max(1, desiredWallCount / 2)
                for (p in 0 until pairs) {
                    repeat(18) {
                        val yBase = rng.nextFloat(360f, 1020f)
                        val xOuter = rng.nextFloat(120f, 240f)
                        val len = rng.nextFloat(130f, 200f)
                        val angle = rng.nextFloat(-0.78f, 0.78f)
                        val s1 = Vec2(xOuter, yBase)
                        val e1 = Vec2(xOuter + cos(angle) * len, yBase + sin(angle) * len)
                        val s2 = Vec2(ArenaBounds.WORLD_WIDTH - s1.x, s1.y)
                        val e2 = Vec2(ArenaBounds.WORLD_WIDTH - e1.x, e1.y)
                        if (e1.x < 430f && isClearForWall(s1, e1) && isClearForWall(s2, e2) &&
                            !segmentsTooClose(s1, e1, s2, e2, 130f)
                        ) {
                            walls.add(WallSegment(nextWallId++, s1, e1))
                            walls.add(WallSegment(nextWallId++, s2, e2))
                            return@repeat
                        }
                    }
                }
            }
            else -> {
                // Asymmetric zigzag / corridor deflectors
                repeat(desiredWallCount) {
                    repeat(28) {
                        val cx = rng.nextFloat(210f, 790f)
                        val cy = rng.nextFloat(370f, 1040f)
                        val halfLen = rng.nextFloat(75f, 115f)
                        val angle = rng.nextFloat(-1.1f, 1.1f)
                        val dx = cos(angle) * halfLen
                        val dy = sin(angle) * halfLen
                        val start = Vec2(cx - dx, cy - dy)
                        val end = Vec2(cx + dx, cy + dy)
                        val inBounds = start.x in 100f..900f && end.x in 100f..900f &&
                            start.y in 320f..1100f && end.y in 320f..1100f
                        if (inBounds && isClearForWall(start, end)) {
                            walls.add(WallSegment(nextWallId++, start, end))
                            return@repeat
                        }
                    }
                }
            }
        }

        // 2. Place Bumpers (symmetric pairs for symmetric archetypes, organic for others)
        if (archetypeIndex == 0 || archetypeIndex == 2) {
            // Optional center boost bumper
            val centerY = rng.nextFloat(620f, 840f)
            val centerRadius = rng.nextFloat(40f, 50f)
            if (isClearForBumper(Vec2(500f, centerY), centerRadius)) {
                bumpers.add(
                    Bumper(
                        id = nextBumperId++,
                        center = Vec2(500f, centerY),
                        radius = centerRadius,
                        kind = if (rng.nextBoolean(boostChance + 0.15f)) BumperKind.BOOST else BumperKind.STANDARD
                    )
                )
            }
            while (bumpers.size + 1 < desiredBumperCount) {
                var placed = false
                repeat(24) {
                    if (placed) return@repeat
                    val x = rng.nextFloat(175f, 380f)
                    val y = rng.nextFloat(380f, 1060f)
                    val r = rng.nextFloat(36f, 48f)
                    val left = Vec2(x, y)
                    val right = Vec2(ArenaBounds.WORLD_WIDTH - x, y)
                    if (isClearForBumper(left, r) && isClearForBumper(right, r) &&
                        left.distanceTo(right) > r * 2f + 110f
                    ) {
                        val kind = if (rng.nextBoolean(boostChance)) BumperKind.BOOST else BumperKind.STANDARD
                        bumpers.add(Bumper(nextBumperId++, left, r, kind))
                        bumpers.add(Bumper(nextBumperId++, right, r, kind))
                        placed = true
                    }
                }
                if (!placed) break
            }
        } else {
            repeat(desiredBumperCount) {
                repeat(32) {
                    val x = rng.nextFloat(165f, 835f)
                    val y = rng.nextFloat(360f, 1080f)
                    val r = rng.nextFloat(36f, 50f)
                    val center = Vec2(x, y)
                    if (isClearForBumper(center, r)) {
                        val kind = if (rng.nextBoolean(boostChance)) BumperKind.BOOST else BumperKind.STANDARD
                        bumpers.add(Bumper(nextBumperId++, center, r, kind))
                        return@repeat
                    }
                }
            }
        }

        // 3. Place Targets in rewarding bankshot lanes across vertical bands
        val bandTop = 300f
        val bandBottom = 1090f
        val bandStep = (bandBottom - bandTop) / desiredTargetCount.toFloat()
        for (idx in 0 until desiredTargetCount) {
            val minY = bandTop + idx * bandStep
            val maxY = min(bandBottom, minY + bandStep + 60f)
            var placed = false
            repeat(40) {
                if (placed) return@repeat
                val tx = when {
                    difficulty == Difficulty.EXPERT && rng.nextBoolean(0.45f) -> {
                        if (rng.nextBoolean()) rng.nextFloat(120f, 290f) else rng.nextFloat(710f, 880f)
                    }
                    else -> rng.nextFloat(140f, 860f)
                }
                val ty = rng.nextFloat(minY, maxY)
                val candidate = Vec2(tx, ty)
                if (isClearForTarget(candidate, targetRadius)) {
                    targets.add(
                        TargetNode(
                            id = nextTargetId++,
                            center = candidate,
                            radius = targetRadius,
                            pulsePhase = idx * 0.9f
                        )
                    )
                    placed = true
                }
            }
        }

        // Fallback guarantee: always at least 2 reachable targets
        if (targets.size < 2) {
            val fallbackPoints = listOf(
                Vec2(240f, 680f),
                Vec2(760f, 680f),
                Vec2(500f, 520f),
                Vec2(500f, 880f)
            )
            for (pt in fallbackPoints) {
                if (targets.size >= 2) break
                if (targets.none { it.center.distanceTo(pt) < 90f }) {
                    targets.add(TargetNode(nextTargetId++, pt, targetRadius, pulsePhase = targets.size * 1.1f))
                }
            }
        }

        val parShots = max(2, (targets.size + 1) / 2 + if (tier >= 5) 1 else 0)
        val baseMaxShots = parShots + 3
        val maxShots = max(3, baseMaxShots + difficulty.extraShots)

        return createLayout(
            levelNumber = levelNumber,
            seed = seed,
            title = "Sector $levelNumber",
            archetype = archetype,
            difficulty = difficulty,
            launcherPos = launcherPos,
            exitPos = exitPos,
            bumpers = bumpers,
            walls = walls,
            targets = targets,
            parShots = parShots,
            maxShots = maxShots,
            dailyDateKey = dailyDateKey
        )
    }

    private fun createLayout(
        levelNumber: Int,
        seed: Long,
        title: String,
        archetype: String,
        difficulty: Difficulty,
        launcherPos: Vec2,
        exitPos: Vec2,
        bumpers: List<Bumper>,
        walls: List<WallSegment>,
        targets: List<TargetNode>,
        parShots: Int,
        maxShots: Int,
        dailyDateKey: String? = null
    ): LevelLayout {
        val baseTargetRaw = targets.size * 160
        val twoStarRaw = baseTargetRaw + max(1, maxShots - parShots - 1) * 140
        val threeStarRaw = baseTargetRaw + max(1, maxShots - parShots) * 210 + 180
        return LevelLayout(
            levelNumber = levelNumber,
            seed = seed,
            title = title,
            archetype = archetype,
            difficulty = difficulty,
            launcherPos = launcherPos,
            exitPortal = ExitPortal(center = exitPos, radius = 44f),
            bumpers = bumpers,
            walls = walls,
            targets = targets,
            parShots = parShots,
            maxShots = maxShots,
            twoStarScore = (twoStarRaw * difficulty.scoreMultiplier).toInt(),
            threeStarScore = (threeStarRaw * difficulty.scoreMultiplier).toInt(),
            dailyDateKey = dailyDateKey
        )
    }

    internal fun distancePointToSegment(p: Vec2, a: Vec2, b: Vec2): Float {
        val ab = b - a
        val abLenSq = ab.lengthSquared()
        if (abLenSq < 1e-4f) return p.distanceTo(a)
        val t = ((p - a).dot(ab) / abLenSq).coerceIn(0f, 1f)
        val proj = a + ab * t
        return p.distanceTo(proj)
    }

    private fun segmentsTooClose(a1: Vec2, a2: Vec2, b1: Vec2, b2: Vec2, minDist: Float): Boolean {
        val midA = Vec2((a1.x + a2.x) * 0.5f, (a1.y + a2.y) * 0.5f)
        val midB = Vec2((b1.x + b2.x) * 0.5f, (b1.y + b2.y) * 0.5f)
        return distancePointToSegment(a1, b1, b2) < minDist ||
            distancePointToSegment(a2, b1, b2) < minDist ||
            distancePointToSegment(midA, b1, b2) < minDist ||
            distancePointToSegment(b1, a1, a2) < minDist ||
            distancePointToSegment(b2, a1, a2) < minDist ||
            distancePointToSegment(midB, a1, a2) < minDist
    }
}
