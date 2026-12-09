package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.game.model.Difficulty

@Entity(tableName = "level_progress", primaryKeys = ["difficulty", "levelNumber"])
data class LevelProgressEntity(
    val difficulty: String,
    val levelNumber: Int,
    val bestScore: Int,
    val bestStars: Int,
    val bestShots: Int,
    val updatedAtMillis: Long
)

@Entity(tableName = "daily_progress", primaryKeys = ["dateKey", "difficulty"])
data class DailyProgressEntity(
    val dateKey: String,
    val difficulty: String,
    val bestScore: Int,
    val bestStars: Int,
    val bestShots: Int,
    val updatedAtMillis: Long
)

@Entity(tableName = "difficulty_unlocks")
data class DifficultyUnlockEntity(
    @PrimaryKey val difficulty: String,
    val highestUnlockedLevel: Int,
    val updatedAtMillis: Long
)

data class LocalProgressSnapshot(
    val unlockedByDifficulty: Map<Difficulty, Int>,
    val levelRecords: List<LevelProgressEntity>,
    val dailyRecords: List<DailyProgressEntity>,
    val latestUpdatedAtMillis: Long
) {
    val totalStars: Int
        get() = levelRecords.sumOf { it.bestStars } + dailyRecords.sumOf { it.bestStars }

    val totalScore: Long
        get() = levelRecords.sumOf { it.bestScore.toLong() } + dailyRecords.sumOf { it.bestScore.toLong() }

    fun highestUnlocked(difficulty: Difficulty): Int =
        (unlockedByDifficulty[difficulty] ?: 1).coerceAtLeast(1)

    fun recordFor(difficulty: Difficulty, levelNumber: Int): LevelProgressEntity? =
        levelRecords.firstOrNull { it.difficulty == difficulty.name && it.levelNumber == levelNumber }

    fun dailyRecordFor(dateKey: String, difficulty: Difficulty): DailyProgressEntity? =
        dailyRecords.firstOrNull { it.dateKey == dateKey && it.difficulty == difficulty.name }
}
