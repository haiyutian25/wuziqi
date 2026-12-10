package com.jasmine.feature.home

import com.jasmine.core.common.AppError
import com.jasmine.core.common.AppResult
import com.jasmine.core.common.NetworkKind
import com.jasmine.core.logger.Logger
import com.jasmine.core.testing.MainDispatcherRule
import com.jasmine.domain.fake.FakeAppLanguageRepository
import com.jasmine.domain.fake.FakeAppUpdateRepository
import com.jasmine.domain.fake.FakeGomokuEngine
import com.jasmine.domain.fake.FakeUiPreferencesRepository
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.AppLanguage
import com.jasmine.domain.model.AppTheme
import com.jasmine.domain.model.EngineMove
import com.jasmine.domain.model.EngineStone
import com.jasmine.domain.model.NavigationStyle
import com.jasmine.domain.repository.GomokuEngine
import com.jasmine.domain.usecase.CheckForUpdateUseCase
import com.jasmine.domain.usecase.RequestAiMoveUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    @Test
    fun placingStoneAlternatesTurns() = runTest(mainRule.dispatcher) {
        val viewModel = Environment().viewModel()
        viewModel.startLocalGame()

        viewModel.onEvent(HomeUiEvent.PlaceStone(112))
        viewModel.onEvent(HomeUiEvent.PlaceStone(113))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(
            listOf(BoardMove(112, Stone.BLACK), BoardMove(113, Stone.WHITE)),
            state.moves,
        )
        assertEquals(Stone.BLACK, state.nextStone)
        assertNull(state.winner)
    }

    @Test
    fun undoHandsTheTurnBack() = runTest(mainRule.dispatcher) {
        val viewModel = Environment().viewModel()
        viewModel.startLocalGame()
        viewModel.onEvent(HomeUiEvent.PlaceStone(112))
        viewModel.onEvent(HomeUiEvent.PlaceStone(113))

        viewModel.onEvent(HomeUiEvent.Undo)
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.moves.size)
        assertEquals(Stone.WHITE, viewModel.uiState.value.nextStone)
    }

    @Test
    fun restartClearsTheBoard() = runTest(mainRule.dispatcher) {
        val viewModel = Environment().viewModel()
        viewModel.startLocalGame()
        viewModel.onEvent(HomeUiEvent.PlaceStone(112))

        viewModel.onEvent(HomeUiEvent.Restart)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.moves.isEmpty())
        assertEquals(Stone.BLACK, viewModel.uiState.value.nextStone)
    }

    @Test
    fun initialScreenIsTheSetupPage() = runTest(mainRule.dispatcher) {
        val viewModel = Environment().viewModel()

        assertEquals(HomeStage.SETUP, viewModel.uiState.value.stage)
    }

    @Test
    fun settingsOpenAndCloseFollowEvents() = runTest(mainRule.dispatcher) {
        val viewModel = Environment().viewModel()

        viewModel.onEvent(HomeUiEvent.OpenSettings)
        viewModel.onEvent(HomeUiEvent.DismissSettings)
        advanceUntilIdle()

        assertEquals(false, viewModel.uiState.value.isSettingsOpen)
    }

    @Test
    fun navigationStyleIsSavedAndExposed() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        val viewModel = environment.viewModel()
        advanceUntilIdle()

        viewModel.onEvent(HomeUiEvent.SetNavigationStyle(NavigationStyle.LIQUID))
        advanceUntilIdle()

        assertEquals(NavigationStyle.LIQUID, environment.uiPreferences.saved.single())
        assertEquals(NavigationStyle.LIQUID, viewModel.uiState.value.navigationStyle)
    }

    @Test
    fun appThemeIsSavedAndExposed() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        val viewModel = environment.viewModel()
        advanceUntilIdle()

        viewModel.onEvent(HomeUiEvent.SetAppTheme(AppTheme.DARK))
        advanceUntilIdle()

        assertEquals(AppTheme.DARK, environment.uiPreferences.savedThemes.single())
        assertEquals(AppTheme.DARK, viewModel.uiState.value.appTheme)
    }

    @Test
    fun appLanguageIsSavedAndExposed() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        val viewModel = environment.viewModel()
        advanceUntilIdle()

        viewModel.onEvent(HomeUiEvent.SetAppLanguage(AppLanguage.ENGLISH))
        advanceUntilIdle()

        assertEquals(AppLanguage.ENGLISH, environment.appLanguage.saved.single())
        assertEquals(AppLanguage.ENGLISH, viewModel.uiState.value.appLanguage)
    }

    @Test
    fun currentVersionIsReadAtStartup() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        environment.appUpdate.currentVersion = "2.3.4"

        val viewModel = environment.viewModel()

        assertEquals("2.3.4", viewModel.uiState.value.currentVersion)
    }

    @Test
    fun checkForUpdateReportsNewerRelease() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        environment.appUpdate.updateAvailable("1.2.0")
        val viewModel = environment.viewModel()

        viewModel.onEvent(HomeUiEvent.CheckForUpdate)
        advanceUntilIdle()

        val check = viewModel.uiState.value.updateCheck
        assertTrue(check is UpdateCheckUi.Available)
        assertEquals("1.2.0", (check as UpdateCheckUi.Available).info.latestVersion)
    }

    @Test
    fun failedUpdateCheckStaysOnPageForRetry() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        val error = AppError.Network(NetworkKind.TIMEOUT)
        environment.appUpdate.result = AppResult.Failure(error)
        val viewModel = environment.viewModel()

        viewModel.onEvent(HomeUiEvent.CheckForUpdate)
        advanceUntilIdle()

        assertEquals(UpdateCheckUi.Failed(error), viewModel.uiState.value.updateCheck)
    }

    @Test
    fun aiAnswersPlayerMove() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        environment.engine.result = AppResult.Success(EngineMove(x = 0, y = 0))
        val viewModel = environment.viewModel()
        viewModel.startGame()

        viewModel.onEvent(HomeUiEvent.PlaceStone(112))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(
            listOf(BoardMove(112, Stone.BLACK), BoardMove(0, Stone.WHITE)),
            state.moves,
        )
        assertEquals(Stone.BLACK, state.nextStone)
        assertFalse(state.aiThinking)
        assertEquals(1, environment.engine.requests.size)
    }

    @Test
    fun aiOpensWhenPlayerTakesWhite() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        environment.engine.result = AppResult.Success(EngineMove(x = 7, y = 7))
        val viewModel = environment.viewModel()

        viewModel.startGame(playerStone = Stone.WHITE)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(BoardMove(112, Stone.BLACK)), state.moves)
        assertEquals(Stone.WHITE, state.nextStone)
        assertFalse(state.aiThinking)
        assertEquals(1, environment.engine.requests.size)
    }

    @Test
    fun playerCannotMoveWhileAiIsThinking() = runTest(mainRule.dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val slowEngine = object : GomokuEngine {
            override suspend fun bestMove(
                stones: List<EngineStone>,
                level: AiLevel,
            ): AppResult<EngineMove> {
                gate.await()
                return AppResult.Success(EngineMove(x = 0, y = 0))
            }

            override fun close() = Unit
        }
        val viewModel = Environment().viewModel(slowEngine)
        viewModel.startGame()

        viewModel.onEvent(HomeUiEvent.PlaceStone(112))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.aiThinking)

        // 引擎还没给结果：轮到 AI 时的点击必须被丢掉
        viewModel.onEvent(HomeUiEvent.PlaceStone(50))
        advanceUntilIdle()
        assertEquals(listOf(BoardMove(112, Stone.BLACK)), viewModel.uiState.value.moves)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(
            listOf(BoardMove(112, Stone.BLACK), BoardMove(0, Stone.WHITE)),
            viewModel.uiState.value.moves,
        )
        assertFalse(viewModel.uiState.value.aiThinking)
    }

    @Test
    fun aiFailureIsExposedAndStopsThinking() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        environment.engine.result = AppResult.Failure(AppError.Unknown)
        val viewModel = environment.viewModel()
        viewModel.startGame()

        viewModel.onEvent(HomeUiEvent.PlaceStone(112))
        advanceUntilIdle()

        assertEquals(AppError.Unknown, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.aiThinking)
        assertTrue(viewModel.uiState.value.aiEnabled)
    }

    @Test
    fun returningToSetupLeavesTheGame() = runTest(mainRule.dispatcher) {
        val environment = Environment()
        val viewModel = environment.viewModel()
        viewModel.startGame()

        viewModel.onEvent(HomeUiEvent.ReturnToSetup)
        advanceUntilIdle()

        assertEquals(HomeStage.SETUP, viewModel.uiState.value.stage)
    }

    private fun HomeViewModel.startGame(playerStone: Stone = Stone.BLACK) {
        onEvent(HomeUiEvent.SelectPlayerStone(playerStone))
        onEvent(HomeUiEvent.StartGame)
    }

    private fun HomeViewModel.startLocalGame() {
        onEvent(HomeUiEvent.SelectLocalGame)
        onEvent(HomeUiEvent.StartGame)
    }

    private class Environment {
        val uiPreferences = FakeUiPreferencesRepository()
        val appLanguage = FakeAppLanguageRepository()
        val appUpdate = FakeAppUpdateRepository()
        val engine = FakeGomokuEngine()
        val logger = object : Logger {
            override fun warn(message: String) = Unit
            override fun error(message: String, throwable: Throwable?) = Unit
        }

        fun viewModel(engine: GomokuEngine = this.engine) = HomeViewModel(
            uiPreferences,
            appLanguage,
            CheckForUpdateUseCase(appUpdate),
            RequestAiMoveUseCase(engine),
            logger,
        )
    }
}
