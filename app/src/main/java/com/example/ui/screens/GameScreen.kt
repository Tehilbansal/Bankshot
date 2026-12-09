package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BankshotSettings
import com.example.game.input.ArenaViewport
import com.example.game.input.SlingshotGestureTracker
import com.example.game.model.GamePhase
import com.example.game.model.GameWorldState
import com.example.game.model.LevelResult
import com.example.game.model.Vec2
import com.example.game.render.BankshotRenderer.drawBankshotWorld
import com.example.ui.components.StarRatingRow
import com.example.ui.components.accentColor
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVortex
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SolarAmber

@Composable
fun GameScreen(
    worldState: GameWorldState?,
    settings: BankshotSettings,
    onStepPhysics: (Float) -> Unit,
    onUpdateAim: (Vec2) -> Unit,
    onCancelAim: () -> Unit,
    onReleaseLaunch: (Vec2) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onNextLevel: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onOpenTutorial: () -> Unit,
    onExitToHome: () -> Unit
) {
    val state = worldState ?: return

    // Intercept system back button: pause while playing, or return home from overlays
    BackHandler {
        when (state.phase) {
            GamePhase.AIMING, GamePhase.IN_FLIGHT -> onPause()
            GamePhase.PAUSED -> onResume()
            GamePhase.CLEARED, GamePhase.FAILED -> onExitToHome()
        }
    }

    // Smooth VSync-aligned frame simulation loop
    val isLoopActive = state.phase == GamePhase.AIMING || state.phase == GamePhase.IN_FLIGHT
    LaunchedEffect(isLoopActive) {
        if (!isLoopActive) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    onStepPhysics(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    val gestureTracker = remember { SlingshotGestureTracker() }
    var lastViewport by remember { mutableStateOf<ArenaViewport?>(null) }
    val diffAccent = state.layout.difficulty.accentColor()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Arcade HUD
            GameHudBar(
                state = state,
                accentColor = diffAccent,
                onPause = onPause,
                onRetry = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

            // Custom Canvas Playfield with Slingshot Drag Input
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("bankshot_game_canvas")
                        .pointerInput(state.layout.seed, state.phase == GamePhase.AIMING) {
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val vp = lastViewport ?: return@detectDragGestures
                                    val pull = gestureTracker.onDragStart(startOffset, vp)
                                    onUpdateAim(pull)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val vp = lastViewport ?: return@detectDragGestures
                                    val pull = gestureTracker.onDragMove(change.position, vp)
                                    onUpdateAim(pull)
                                },
                                onDragEnd = {
                                    val pull = gestureTracker.onDragEnd()
                                    onReleaseLaunch(pull)
                                },
                                onDragCancel = {
                                    gestureTracker.onDragCancel()
                                    onCancelAim()
                                }
                            )
                        }
                ) {
                    lastViewport = drawBankshotWorld(state)
                }

                // Dynamic Bank Combo Callout Pill
                if (state.phase == GamePhase.IN_FLIGHT && state.currentShotBanks >= 2) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = NeonMagenta.copy(alpha = 0.22f),
                        border = BorderStroke(1.5.dp, NeonMagenta)
                    ) {
                        Text(
                            text = stringResource(R.string.hud_bank_combo, state.currentShotBanks),
                            style = MaterialTheme.typography.titleSmall,
                            color = NeonMagenta,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Bottom Guidance Strip
            val hintText = when {
                state.phase == GamePhase.AIMING && state.aimPreview.active && state.aimPreview.isCancelledZone ->
                    "Drag further back to power up (or release to cancel)"
                state.exitUnlocked -> stringResource(R.string.hud_exit_unlocked)
                state.phase == GamePhase.AIMING -> stringResource(R.string.hud_drag_hint)
                else -> "${state.layout.title} • ${state.layout.archetype}"
            }
            val hintColor = if (state.exitUnlocked) EmeraldVortex else MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelMedium,
                color = hintColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = state.phase == GamePhase.PAUSED,
            enter = fadeIn() + scaleIn(initialScale = 0.95f),
            exit = fadeOut()
        ) {
            PauseOverlay(
                levelLabel = if (state.layout.isDaily) "DAILY CHALLENGE" else "LEVEL ${state.layout.levelNumber}",
                settings = settings,
                onResume = onResume,
                onRetry = onRetry,
                onToggleSound = onToggleSound,
                onToggleHaptics = onToggleHaptics,
                onOpenTutorial = onOpenTutorial,
                onExitHome = onExitToHome
            )
        }

        // Results Overlay (Cleared or Out of Shots)
        val result = state.result
        AnimatedVisibility(
            visible = result != null && (state.phase == GamePhase.CLEARED || state.phase == GamePhase.FAILED),
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut()
        ) {
            if (result != null) {
                ResultsOverlay(
                    result = result,
                    onNextLevel = onNextLevel,
                    onRetry = onRetry,
                    onExitHome = onExitToHome
                )
            }
        }
    }
}

@Composable
private fun GameHudBar(
    state: GameWorldState,
    accentColor: Color,
    onPause: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPause,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("game_pause_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.cd_pause_button),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (state.layout.isDaily) "DAILY" else "LVL ${state.layout.levelNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor
                )
                Text(
                    text = state.layout.difficulty.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HudMetric(
                label = stringResource(R.string.hud_targets),
                value = "${state.remainingTargetsCount}",
                color = if (state.exitUnlocked) EmeraldVortex else SolarAmber
            )

            HudMetric(
                label = stringResource(R.string.hud_shots),
                value = "${state.shotsRemaining}",
                color = if (state.shotsRemaining <= 1) DangerCoral else ElectricCyan
            )

            HudMetric(
                label = stringResource(R.string.hud_score),
                value = "${state.displayScore}",
                color = MaterialTheme.colorScheme.onSurface
            )

            IconButton(
                onClick = onRetry,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("game_restart_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.cd_restart_button),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun HudMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun PauseOverlay(
    levelLabel: String,
    settings: BankshotSettings,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onOpenTutorial: () -> Unit,
    onExitHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg.copy(alpha = 0.82f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = levelLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Text(
                    text = stringResource(R.string.paused_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = if (settings.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Text(stringResource(R.string.settings_sound_label), style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = onToggleSound,
                        modifier = Modifier.testTag("pause_sound_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Vibration,
                            contentDescription = null,
                            tint = NeonMagenta
                        )
                        Text(stringResource(R.string.settings_haptics_label), style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        modifier = Modifier.testTag("pause_haptics_switch")
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pause_resume_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_resume).uppercase(), style = MaterialTheme.typography.labelLarge)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pause_retry_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.action_restart))
                    }
                    OutlinedButton(
                        onClick = onOpenTutorial,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pause_tutorial_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.action_tutorial))
                    }
                }

                OutlinedButton(
                    onClick = onExitHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pause_home_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_back_home))
                }
            }
        }
    }
}

@Composable
private fun ResultsOverlay(
    result: LevelResult,
    onNextLevel: () -> Unit,
    onRetry: () -> Unit,
    onExitHome: () -> Unit
) {
    val accent = if (result.cleared) EmeraldVortex else DangerCoral
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg.copy(alpha = 0.85f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.8.dp, accent.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (result.dailyDateKey != null) {
                        "DAILY ${result.dailyDateKey} • ${result.difficulty.displayName.uppercase()}"
                    } else {
                        "LEVEL ${result.levelNumber} • ${result.difficulty.displayName.uppercase()}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )

                Text(
                    text = stringResource(
                        if (result.cleared) R.string.result_cleared_title else R.string.result_failed_title
                    ),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                if (result.cleared) {
                    StarRatingRow(stars = result.stars, starSize = 38.dp)
                    if (result.isNewBest) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SolarAmber.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, SolarAmber)
                        ) {
                            Text(
                                text = stringResource(R.string.result_new_best),
                                style = MaterialTheme.typography.labelMedium,
                                color = SolarAmber,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScoreBreakdownRow(stringResource(R.string.result_target_points), "${result.targetAndBankScore}")
                        if (result.cleared) {
                            ScoreBreakdownRow(stringResource(R.string.result_shot_bonus), "+${result.unusedShotBonus}")
                        }
                        ScoreBreakdownRow("Best Bank Combo", "x${result.maxBankCombo}")
                        ScoreBreakdownRow("Shots Used", "${result.shotsUsed}")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.result_total_score),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${result.finalScore}",
                                style = MaterialTheme.typography.titleLarge,
                                color = accent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (result.cleared) {
                    Button(
                        onClick = onNextLevel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("result_next_level_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldVortex,
                            contentColor = MidnightBg
                        )
                    ) {
                        Text(
                            text = if (result.dailyDateKey != null) "PLAY ENDLESS" else stringResource(R.string.action_next_level).uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("result_retry_primary_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = MidnightBg
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.action_restart).uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (result.cleared) {
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("result_retry_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(stringResource(R.string.action_restart))
                        }
                    }
                    OutlinedButton(
                        onClick = onExitHome,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("result_home_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.action_back_home))
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreBreakdownRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
