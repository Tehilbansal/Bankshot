package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BankshotDatabase
import com.example.data.local.BankshotSettings
import com.example.data.local.LocalProgressRepository
import com.example.data.local.LocalProgressSnapshot
import com.example.data.local.SettingsRepository
import com.example.game.audio.ArcadeFeedbackEngine
import com.example.game.level.LevelGenerator
import com.example.game.model.AimPreview
import com.example.game.model.Difficulty
import com.example.game.model.GamePhase
import com.example.game.model.GameWorldState
import com.example.game.model.PhysicsEventType
import com.example.game.model.Vec2
import com.example.game.physics.PhysicsEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BankshotViewModel(
    private val localProgressRepo: LocalProgressRepository,
    private val settingsRepo: SettingsRepository,
    private val feedbackEngine: ArcadeFeedbackEngine
) : ViewModel() {

    val settings: StateFlow<BankshotSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BankshotSettings()
    )

    val progress: StateFlow<LocalProgressSnapshot> = localProgressRepo.progressFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LocalProgressSnapshot(
            unlockedByDifficulty = Difficulty.entries.associateWith { 1 },
            levelRecords = emptyList(),
            dailyRecords = emptyList(),
            latestUpdatedAtMillis = 0L
        )
    )

    private val _gameWorld = MutableStateFlow<GameWorldState?>(null)
    val gameWorld: StateFlow<GameWorldState?> = _gameWorld.asStateFlow()

    private val _lastAimPowerBucket = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collectLatest { s ->
                feedbackEngine.soundEnabled = s.soundEnabled
                feedbackEngine.hapticsEnabled = s.hapticsEnabled
            }
        }
    }

    fun startEndlessLevel(levelNumber: Int, difficulty: Difficulty = settings.value.selectedDifficulty) {
        val layout = LevelGenerator.generateEndlessLevel(levelNumber, difficulty)
        _gameWorld.value = PhysicsEngine.createInitialState(layout)
    }

    fun startDailyChallenge(difficulty: Difficulty = settings.value.selectedDifficulty) {
        val today = LevelGenerator.todayDateKey()
        val layout = LevelGenerator.generateDailyChallenge(today, difficulty)
        _gameWorld.value = PhysicsEngine.createInitialState(layout)
    }

    fun retryCurrentLevel() {
        val current = _gameWorld.value ?: return
        _gameWorld.value = PhysicsEngine.createInitialState(current.layout)
    }

    fun nextEndlessLevel() {
        val current = _gameWorld.value ?: return
        if (current.layout.isDaily) {
            val nextLevel = progress.value.highestUnlocked(current.layout.difficulty)
            startEndlessLevel(nextLevel, current.layout.difficulty)
        } else {
            startEndlessLevel(current.layout.levelNumber + 1, current.layout.difficulty)
        }
    }

    fun updateAim(pullVector: Vec2) {
        val current = _gameWorld.value ?: return
        if (current.phase != GamePhase.AIMING) return
        val preview = PhysicsEngine.computeAimPreview(current, pullVector)
        val bucket = (preview.powerFraction * 5f).toInt()
        if (!preview.isCancelledZone && bucket != _lastAimPowerBucket.value) {
            _lastAimPowerBucket.value = bucket
            feedbackEngine.playAimTick()
        }
        _gameWorld.value = current.copy(aimPreview = preview)
    }

    fun cancelAim() {
        _lastAimPowerBucket.value = 0
        _gameWorld.update { state ->
            state?.copy(aimPreview = AimPreview())
        }
    }

    fun releaseLaunch(pullVector: Vec2) {
        _lastAimPowerBucket.value = 0
        val current = _gameWorld.value ?: return
        if (current.phase != GamePhase.AIMING) return
        val output = PhysicsEngine.launchBall(current, pullVector)
        _gameWorld.value = output.state
        output.events.forEach { feedbackEngine.handleEvent(it) }
    }

    fun stepPhysics(deltaSec: Float) {
        val current = _gameWorld.value ?: return
        val output = PhysicsEngine.step(current, deltaSec)
        if (output.state !== current) {
            _gameWorld.value = output.state
        }
        for (ev in output.events) {
            feedbackEngine.handleEvent(ev)
            if (ev.type == PhysicsEventType.LEVEL_CLEARED) {
                persistClear(output.state)
            }
        }
    }

    fun pauseGame() {
        _gameWorld.update { state ->
            if (state == null) null
            else if (state.phase == GamePhase.AIMING || state.phase == GamePhase.IN_FLIGHT) {
                state.copy(phase = GamePhase.PAUSED, aimPreview = AimPreview())
            } else state
        }
    }

    fun resumeGame() {
        _gameWorld.update { state ->
            if (state == null || state.phase != GamePhase.PAUSED) state
            else {
                val restoredPhase = if (state.ball.inFlight) GamePhase.IN_FLIGHT else GamePhase.AIMING
                state.copy(phase = restoredPhase)
            }
        }
    }

    fun setDifficulty(difficulty: Difficulty) {
        viewModelScope.launch { settingsRepo.setSelectedDifficulty(difficulty) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    }

    fun markTutorialSeen() {
        viewModelScope.launch { settingsRepo.markTutorialSeen() }
    }

    fun resetLocalProgress() {
        viewModelScope.launch {
            localProgressRepo.resetAllLocalProgress()
        }
    }

    private fun persistClear(clearedState: GameWorldState) {
        val result = clearedState.result ?: return
        if (!result.cleared) return
        viewModelScope.launch {
            val isNewBest = if (result.dailyDateKey != null) {
                localProgressRepo.recordDailyChallengeClear(
                    dateKey = result.dailyDateKey,
                    difficulty = result.difficulty,
                    score = result.finalScore,
                    stars = result.stars,
                    shotsUsed = result.shotsUsed
                )
            } else {
                localProgressRepo.recordEndlessLevelClear(
                    difficulty = result.difficulty,
                    levelNumber = result.levelNumber,
                    score = result.finalScore,
                    stars = result.stars,
                    shotsUsed = result.shotsUsed
                )
            }
            if (isNewBest) {
                _gameWorld.update { state ->
                    if (state?.result != null) {
                        state.copy(result = state.result.copy(isNewBest = true))
                    } else state
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        feedbackEngine.release()
    }

    companion object {
        fun create(context: Context): BankshotViewModel {
            val appCtx = context.applicationContext
            val db = BankshotDatabase.getInstance(appCtx)
            val localRepo = LocalProgressRepository(db.bankshotDao())
            val settingsRepo = SettingsRepository(appCtx)
            val feedback = ArcadeFeedbackEngine(appCtx)
            return BankshotViewModel(
                localProgressRepo = localRepo,
                settingsRepo = settingsRepo,
                feedbackEngine = feedback
            )
        }
    }
}
