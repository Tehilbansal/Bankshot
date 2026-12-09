package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LocalProgressSnapshot
import com.example.game.model.Difficulty
import com.example.ui.components.DifficultySelectorRow
import com.example.ui.components.StarRatingRow
import com.example.ui.components.accentColor
import com.example.ui.theme.MidnightBg
import kotlin.math.max

@Composable
fun LevelSelectScreen(
    selectedDifficulty: Difficulty,
    progress: LocalProgressSnapshot,
    onSelectDifficulty: (Difficulty) -> Unit,
    onPlayLevel: (Int, Difficulty) -> Unit,
    onBack: () -> Unit
) {
    val highestUnlocked = progress.highestUnlocked(selectedDifficulty)
    var visibleCount by remember(selectedDifficulty, highestUnlocked) {
        mutableIntStateOf(max(30, ((highestUnlocked + 14) / 6) * 6))
    }
    val accent = selectedDifficulty.accentColor()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("levels_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.action_levels).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Deterministic seeded courts • 1 to ∞",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            DifficultySelectorRow(
                selected = selectedDifficulty,
                onSelect = onSelectDifficulty
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onPlayLevel(highestUnlocked, selectedDifficulty) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("levels_jump_latest_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = MidnightBg
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(
                    text = "CONTINUE LEVEL $highestUnlocked",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleCount) { index ->
                    val levelNum = index + 1
                    val unlocked = levelNum <= highestUnlocked
                    val record = progress.recordFor(selectedDifficulty, levelNum)
                    val isCurrent = levelNum == highestUnlocked

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.95f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = unlocked) {
                                onPlayLevel(levelNum, selectedDifficulty)
                            }
                            .testTag("level_tile_$levelNum"),
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isCurrent -> accent.copy(alpha = 0.2f)
                            unlocked -> MaterialTheme.colorScheme.surface
                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (isCurrent) 1.8.dp else 1.dp,
                            color = when {
                                isCurrent -> accent
                                record != null -> accent.copy(alpha = 0.45f)
                                unlocked -> MaterialTheme.colorScheme.outline
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (levelNum <= 5) "CORE" else "SEED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unlocked) accent.copy(alpha = 0.85f) else MaterialTheme.colorScheme.outline
                            )

                            Text(
                                text = "$levelNum",
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                            )

                            if (!unlocked) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Locked",
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else if (record != null) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    StarRatingRow(stars = record.bestStars, starSize = 14.dp)
                                    Text(
                                        text = "${record.bestScore}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Text(
                                    text = "PLAY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedButton(
                        onClick = { visibleCount += 24 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .heightIn(min = 48.dp)
                            .testTag("levels_load_more_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("SHOW MORE ENDLESS LEVELS (${visibleCount + 1}–${visibleCount + 24})")
                    }
                }
            }
        }
    }
}
