package com.example.data.local

import com.example.game.model.Difficulty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.max
import kotlin.math.min

/**
 * Offline-first progression repository backed by Room.
 * All gameplay reads and writes succeed immediately offline without network or auth.
 */
class LocalProgressRepository(private val dao: BankshotDao) {

    val progressFlow: Flow<LocalProgressSnapshot> = combine(
        dao.observeDifficultyUnlocks(),
        dao.observeAllLevelProgress(),
        dao.observeAllDailyProgress()
    ) { unlocks, levels, dailies ->
        buildSnapshot(unlocks, levels, dailies)
    }

    suspend fun getSnapshotOnce(): LocalProgressSnapshot {
        return buildSnapshot(
            dao.getDifficultyUnlocksOnce(),
            dao.getAllLevelProgressOnce(),
            dao.getAllDailyProgressOnce()
        )
    }

    /**
     * Records a cleared endless level, unlocks the next level, and returns true if this beat the previous best score.
     */
    suspend fun recordEndlessLevelClear(
        difficulty: Difficulty,
        levelNumber: Int,
        score: Int,
        stars: Int,
        shotsUsed: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = dao.getLevelProgress(difficulty.name, levelNumber)
        val isNewBest = existing == null || score > existing.bestScore
        val merged = LevelProgressEntity(
            difficulty = difficulty.name,
            levelNumber = levelNumber,
            bestScore = max(existing?.bestScore ?: 0, score),
            bestStars = max(existing?.bestStars ?: 0, stars.coerceIn(1, 3)),
            bestShots = if (existing == null || existing.bestShots <= 0) shotsUsed else min(existing.bestShots, shotsUsed),
            updatedAtMillis = nowMillis
        )
        dao.upsertLevelProgress(merged)

        val currentUnlock = dao.getDifficultyUnlock(difficulty.name)?.highestUnlockedLevel ?: 1
        val nextUnlock = max(currentUnlock, levelNumber + 1)
        dao.upsertDifficultyUnlock(
            DifficultyUnlockEntity(
                difficulty = difficulty.name,
                highestUnlockedLevel = nextUnlock,
                updatedAtMillis = nowMillis
            )
        )
        return isNewBest
    }

    suspend fun recordDailyChallengeClear(
        dateKey: String,
        difficulty: Difficulty,
        score: Int,
        stars: Int,
        shotsUsed: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = dao.getDailyProgress(dateKey, difficulty.name)
        val isNewBest = existing == null || score > existing.bestScore
        val merged = DailyProgressEntity(
            dateKey = dateKey,
            difficulty = difficulty.name,
            bestScore = max(existing?.bestScore ?: 0, score),
            bestStars = max(existing?.bestStars ?: 0, stars.coerceIn(1, 3)),
            bestShots = if (existing == null || existing.bestShots <= 0) shotsUsed else min(existing.bestShots, shotsUsed),
            updatedAtMillis = nowMillis
        )
        dao.upsertDailyProgress(merged)
        return isNewBest
    }

    suspend fun applyMergedSnapshot(snapshot: LocalProgressSnapshot) {
        val now = snapshot.latestUpdatedAtMillis.coerceAtLeast(System.currentTimeMillis())
        val unlockEntities = Difficulty.entries.map { diff ->
            DifficultyUnlockEntity(
                difficulty = diff.name,
                highestUnlockedLevel = snapshot.highestUnlocked(diff),
                updatedAtMillis = now
            )
        }
        dao.replaceMergedState(
            unlocks = unlockEntities,
            levels = snapshot.levelRecords,
            dailies = snapshot.dailyRecords
        )
    }

    suspend fun resetAllLocalProgress() {
        dao.resetAllLocalProgress()
    }

    private fun buildSnapshot(
        unlocks: List<DifficultyUnlockEntity>,
        levels: List<LevelProgressEntity>,
        dailies: List<DailyProgressEntity>
    ): LocalProgressSnapshot {
        val unlockMap = Difficulty.entries.associateWith { diff ->
            val fromTable = unlocks.firstOrNull { it.difficulty == diff.name }?.highestUnlockedLevel ?: 1
            val fromLevels = (levels.filter { it.difficulty == diff.name }.maxOfOrNull { it.levelNumber } ?: 0) + 1
            max(1, max(fromTable, fromLevels))
        }
        val maxTs = listOfNotNull(
            unlocks.maxOfOrNull { it.updatedAtMillis },
            levels.maxOfOrNull { it.updatedAtMillis },
            dailies.maxOfOrNull { it.updatedAtMillis }
        ).maxOrNull() ?: 0L

        return LocalProgressSnapshot(
            unlockedByDifficulty = unlockMap,
            levelRecords = levels,
            dailyRecords = dailies,
            latestUpdatedAtMillis = maxTs
        )
    }
}
