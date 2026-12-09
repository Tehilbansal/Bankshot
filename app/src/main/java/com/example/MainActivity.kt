package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.BankshotViewModel
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LevelSelectScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TutorialScreen
import com.example.ui.theme.BankshotTheme

const val ROUTE_HOME = "home"
const val ROUTE_GAME = "game"
const val ROUTE_LEVELS = "levels"
const val ROUTE_TUTORIAL = "tutorial"
const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            BankshotTheme {
                BankshotApp()
            }
        }
    }
}

@Composable
fun BankshotApp() {
    val navController = rememberNavController()

    val viewModel: BankshotViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                BankshotViewModel.create(app)
            }
        }
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val gameWorld by viewModel.gameWorld.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                settings = settings,
                progress = progress,
                onSelectDifficulty = viewModel::setDifficulty,
                onPlayLevel = { levelNum, diff ->
                    viewModel.startEndlessLevel(levelNum, diff)
                    navController.navigate(ROUTE_GAME)
                },
                onPlayDaily = { diff ->
                    viewModel.startDailyChallenge(diff)
                    navController.navigate(ROUTE_GAME)
                },
                onOpenLevels = { navController.navigate(ROUTE_LEVELS) },
                onOpenTutorial = { navController.navigate(ROUTE_TUTORIAL) },
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) }
            )
        }

        composable(ROUTE_GAME) {
            GameScreen(
                worldState = gameWorld,
                settings = settings,
                onStepPhysics = viewModel::stepPhysics,
                onUpdateAim = viewModel::updateAim,
                onCancelAim = viewModel::cancelAim,
                onReleaseLaunch = viewModel::releaseLaunch,
                onPause = viewModel::pauseGame,
                onResume = viewModel::resumeGame,
                onRetry = viewModel::retryCurrentLevel,
                onNextLevel = viewModel::nextEndlessLevel,
                onToggleSound = viewModel::setSoundEnabled,
                onToggleHaptics = viewModel::setHapticsEnabled,
                onOpenTutorial = { navController.navigate(ROUTE_TUTORIAL) },
                onExitToHome = {
                    navController.popBackStack(ROUTE_HOME, inclusive = false)
                }
            )
        }

        composable(ROUTE_LEVELS) {
            LevelSelectScreen(
                selectedDifficulty = settings.selectedDifficulty,
                progress = progress,
                onSelectDifficulty = viewModel::setDifficulty,
                onPlayLevel = { levelNum, diff ->
                    viewModel.startEndlessLevel(levelNum, diff)
                    navController.navigate(ROUTE_GAME)
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(ROUTE_TUTORIAL) {
            TutorialScreen(
                onFinish = {
                    viewModel.markTutorialSeen()
                    navController.popBackStack()
                }
            )
        }

        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                settings = settings,
                onToggleSound = viewModel::setSoundEnabled,
                onToggleHaptics = viewModel::setHapticsEnabled,
                onSelectDifficulty = viewModel::setDifficulty,
                onOpenTutorial = { navController.navigate(ROUTE_TUTORIAL) },
                onResetLocalProgress = viewModel::resetLocalProgress,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
