package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BankshotDao {

    @Query("SELECT * FROM level_progress ORDER BY levelNumber ASC")
    fun observeAllLevelProgress(): Flow<List<LevelProgressEntity>>

    @Query("SELECT * FROM daily_progress ORDER BY dateKey DESC")
    fun observeAllDailyProgress(): Flow<List<DailyProgressEntity>>

    @Query("SELECT * FROM difficulty_unlocks")
    fun observeDifficultyUnlocks(): Flow<List<DifficultyUnlockEntity>>

    @Query("SELECT * FROM level_progress")
    suspend fun getAllLevelProgressOnce(): List<LevelProgressEntity>

    @Query("SELECT * FROM daily_progress")
    suspend fun getAllDailyProgressOnce(): List<DailyProgressEntity>

    @Query("SELECT * FROM difficulty_unlocks")
    suspend fun getDifficultyUnlocksOnce(): List<DifficultyUnlockEntity>

    @Query("SELECT * FROM level_progress WHERE difficulty = :difficulty AND levelNumber = :levelNumber LIMIT 1")
    suspend fun getLevelProgress(difficulty: String, levelNumber: Int): LevelProgressEntity?

    @Query("SELECT * FROM daily_progress WHERE dateKey = :dateKey AND difficulty = :difficulty LIMIT 1")
    suspend fun getDailyProgress(dateKey: String, difficulty: String): DailyProgressEntity?

    @Query("SELECT * FROM difficulty_unlocks WHERE difficulty = :difficulty LIMIT 1")
    suspend fun getDifficultyUnlock(difficulty: String): DifficultyUnlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLevelProgress(entity: LevelProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLevelProgressAll(entities: List<LevelProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyProgress(entity: DailyProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyProgressAll(entities: List<DailyProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDifficultyUnlock(entity: DifficultyUnlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDifficultyUnlocksAll(entities: List<DifficultyUnlockEntity>)

    @Query("DELETE FROM level_progress")
    suspend fun clearLevelProgress()

    @Query("DELETE FROM daily_progress")
    suspend fun clearDailyProgress()

    @Query("DELETE FROM difficulty_unlocks")
    suspend fun clearDifficultyUnlocks()

    @Transaction
    suspend fun replaceMergedState(
        unlocks: List<DifficultyUnlockEntity>,
        levels: List<LevelProgressEntity>,
        dailies: List<DailyProgressEntity>
    ) {
        upsertDifficultyUnlocksAll(unlocks)
        upsertLevelProgressAll(levels)
        upsertDailyProgressAll(dailies)
    }

    @Transaction
    suspend fun resetAllLocalProgress() {
        clearLevelProgress()
        clearDailyProgress()
        clearDifficultyUnlocks()
    }
}
