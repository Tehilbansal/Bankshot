package com.example

import com.example.data.local.BankshotDao
import com.example.data.local.DailyProgressEntity
import com.example.data.local.DifficultyUnlockEntity
import com.example.data.local.LevelProgressEntity
import com.example.data.local.LocalProgressRepository
import com.example.game.level.LevelGenerator
import com.example.game.model.Difficulty
import com.example.game.model.GamePhase
import com.example.game.model.PhysicsEventType
import com.example.game.model.Vec2
import com.example.game.physics.PhysicsEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BankshotEngineUnitTest {

    @Test
    fun levelGenerator_isDeterministicAndFairAcrossEndlessRange() {
        val level12a = LevelGenerator.generateEndlessLevel(12, Difficulty.STANDARD)
        val level12b = LevelGenerator.generateEndlessLevel(12, Difficulty.STANDARD)
        assertEquals(level12a.seed, level12b.seed)
        assertEquals(level12a.bumpers, level12b.bumpers)
        assertEquals(level12a.walls, level12b.walls)
        assertEquals(level12a.targets, level12b.targets)

        val level12Expert = LevelGenerator.generateEndlessLevel(12, Difficulty.EXPERT)
        assertNotEquals(level12a.seed, level12Expert.seed)

        // Verify levels 1..100 across all difficulties satisfy playability invariants
        for (diff in Difficulty.entries) {
            for (lvl in 1..100) {
                val layout = LevelGenerator.generateEndlessLevel(lvl, diff)
                assertTrue("Level $lvl ($diff) must have >= 2 targets", layout.targets.size >= 2)
                assertTrue("Level $lvl ($diff) must have >= 3 shots", layout.maxShots >= 3)
                assertTrue(
                    "Exit must be well separated from launcher on level $lvl",
                    layout.exitPortal.center.distanceTo(layout.launcherPos) > 600f
                )
            }
        }
    }

    @Test
    fun dailyChallenge_isDeterministicForSameDate() {
        val d1 = LevelGenerator.generateDailyChallenge("2026-12-03", Difficulty.STANDARD)
        val d2 = LevelGenerator.generateDailyChallenge("2026-12-03", Difficulty.STANDARD)
        val dNext = LevelGenerator.generateDailyChallenge("2026-12-04", Difficulty.STANDARD)

        assertTrue(d1.isDaily)
        assertEquals(d1.seed, d2.seed)
        assertEquals(d1.targets, d2.targets)
        assertNotEquals(d1.seed, dNext.seed)
    }

    @Test
    fun physicsEngine_launchBouncesAndScoresBankCombo() {
        val layout = LevelGenerator.generateEndlessLevel(1, Difficulty.STANDARD)
        val initial = PhysicsEngine.createInitialState(layout)

        // Pull down-right so ball launches up-left toward left rail / first target
        val pull = Vec2(130f, 150f)
        val preview = PhysicsEngine.computeAimPreview(initial, pull)
        assertTrue(preview.active)
        assertFalse(preview.isCancelledZone)
        assertTrue(preview.trajectoryPoints.size >= 2)

        val launchOut = PhysicsEngine.launchBall(initial, pull)
        assertEquals(GamePhase.IN_FLIGHT, launchOut.state.phase)
        assertEquals(layout.maxShots - 1, launchOut.state.shotsRemaining)
        assertTrue(launchOut.events.any { it.type == PhysicsEventType.LAUNCH })
        assertTrue(launchOut.state.ball.velocity.y < 0f)

        var state = launchOut.state
        var sawBounce = false
        repeat(180) {
            val step = PhysicsEngine.step(state, 1f / 60f)
            state = step.state
            if (step.events.any {
                    it.type == PhysicsEventType.RAIL_BOUNCE ||
                        it.type == PhysicsEventType.BUMPER_HIT ||
                        it.type == PhysicsEventType.WALL_BOUNCE
                }
            ) {
                sawBounce = true
            }
        }
        assertTrue("Ball launched at angled rail should trigger a bank bounce", sawBounce)
        assertTrue("Max bank combo should be >= 1 after bounce", state.maxBankCombo >= 1)
    }

    @Test
    fun localProgressRepository_persistsBestScoresUnlocksDailyAndResets() = runTest {
        val dao = InMemoryBankshotDao()
        val repo = LocalProgressRepository(dao)

        val firstClearNewBest = repo.recordEndlessLevelClear(
            difficulty = Difficulty.STANDARD,
            levelNumber = 1,
            score = 1500,
            stars = 2,
            shotsUsed = 3,
            nowMillis = 1_000L
        )
        assertTrue(firstClearNewBest)

        val lowerReplayNewBest = repo.recordEndlessLevelClear(
            difficulty = Difficulty.STANDARD,
            levelNumber = 1,
            score = 1200,
            stars = 3,
            shotsUsed = 2,
            nowMillis = 2_000L
        )
        assertFalse(lowerReplayNewBest)

        repo.recordDailyChallengeClear(
            dateKey = "2026-12-07",
            difficulty = Difficulty.STANDARD,
            score = 2100,
            stars = 3,
            shotsUsed = 2,
            nowMillis = 3_000L
        )

        // Simulate reading back from persisted storage after app restart via fresh repository instance
        val restartedRepo = LocalProgressRepository(dao)
        val snapshot = restartedRepo.getSnapshotOnce()
        assertEquals(2, snapshot.highestUnlocked(Difficulty.STANDARD))
        assertEquals(1, snapshot.highestUnlocked(Difficulty.CHILL))

        val level1 = snapshot.recordFor(Difficulty.STANDARD, 1)!!
        assertEquals(1500, level1.bestScore)
        assertEquals(3, level1.bestStars)
        assertEquals(2, level1.bestShots)

        val daily = snapshot.dailyRecordFor("2026-12-07", Difficulty.STANDARD)!!
        assertEquals(2100, daily.bestScore)
        assertEquals(3, daily.bestStars)

        restartedRepo.resetAllLocalProgress()
        val resetSnapshot = restartedRepo.getSnapshotOnce()
        assertEquals(1, resetSnapshot.highestUnlocked(Difficulty.STANDARD))
        assertTrue(resetSnapshot.levelRecords.isEmpty())
        assertTrue(resetSnapshot.dailyRecords.isEmpty())
    }

    private class InMemoryBankshotDao : BankshotDao {
        private val levels = MutableStateFlow<Map<Pair<String, Int>, LevelProgressEntity>>(emptyMap())
        private val dailies = MutableStateFlow<Map<Pair<String, String>, DailyProgressEntity>>(emptyMap())
        private val unlocks = MutableStateFlow<Map<String, DifficultyUnlockEntity>>(emptyMap())

        override fun observeAllLevelProgress(): Flow<List<LevelProgressEntity>> =
            levels.map { it.values.toList() }

        override suspend fun getAllLevelProgressOnce(): List<LevelProgressEntity> =
            levels.value.values.toList()

        override suspend fun getLevelProgress(difficulty: String, levelNumber: Int): LevelProgressEntity? =
            levels.value[difficulty to levelNumber]

        override suspend fun upsertLevelProgress(entity: LevelProgressEntity) {
            levels.value = levels.value + ((entity.difficulty to entity.levelNumber) to entity)
        }

        override suspend fun upsertLevelProgressAll(entities: List<LevelProgressEntity>) {
            levels.value = levels.value + entities.associateBy { it.difficulty to it.levelNumber }
        }

        override fun observeAllDailyProgress(): Flow<List<DailyProgressEntity>> =
            dailies.map { it.values.toList() }

        override suspend fun getAllDailyProgressOnce(): List<DailyProgressEntity> =
            dailies.value.values.toList()

        override suspend fun getDailyProgress(dateKey: String, difficulty: String): DailyProgressEntity? =
            dailies.value[dateKey to difficulty]

        override suspend fun upsertDailyProgress(entity: DailyProgressEntity) {
            dailies.value = dailies.value + ((entity.dateKey to entity.difficulty) to entity)
        }

        override suspend fun upsertDailyProgressAll(entities: List<DailyProgressEntity>) {
            dailies.value = dailies.value + entities.associateBy { it.dateKey to it.difficulty }
        }

        override fun observeDifficultyUnlocks(): Flow<List<DifficultyUnlockEntity>> =
            unlocks.map { it.values.toList() }

        override suspend fun getDifficultyUnlocksOnce(): List<DifficultyUnlockEntity> =
            unlocks.value.values.toList()

        override suspend fun getDifficultyUnlock(difficulty: String): DifficultyUnlockEntity? =
            unlocks.value[difficulty]

        override suspend fun upsertDifficultyUnlock(entity: DifficultyUnlockEntity) {
            unlocks.value = unlocks.value + (entity.difficulty to entity)
        }

        override suspend fun upsertDifficultyUnlocksAll(entities: List<DifficultyUnlockEntity>) {
            unlocks.value = unlocks.value + entities.associateBy { it.difficulty }
        }

        override suspend fun clearLevelProgress() {
            levels.value = emptyMap()
        }

        override suspend fun clearDailyProgress() {
            dailies.value = emptyMap()
        }

        override suspend fun clearDifficultyUnlocks() {
            unlocks.value = emptyMap()
        }
    }
}
