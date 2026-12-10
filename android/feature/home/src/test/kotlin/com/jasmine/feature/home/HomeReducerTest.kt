package com.jasmine.feature.home

import com.jasmine.core.common.AppError
import com.jasmine.core.ui.EffectKind
import com.jasmine.core.ui.PendingEffect
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.AppLanguage
import com.jasmine.domain.model.AppTheme
import com.jasmine.domain.model.NavigationStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeReducerTest {
    @Test
    fun firstStoneIsBlackAndTurnPassesToWhite() {
        val state = HomeReducer.reduce(HomeUiState(), HomeMutation.StonePlaced(112))

        assertEquals(listOf(BoardMove(112, Stone.BLACK)), state.moves)
        assertEquals(Stone.WHITE, state.nextStone)
        assertNull(state.winner)
        assertFalse(state.isFinished)
    }

    @Test
    fun occupiedCellIsIgnored() {
        val first = HomeReducer.reduce(HomeUiState(), HomeMutation.StonePlaced(112))
        val second = HomeReducer.reduce(first, HomeMutation.StonePlaced(112))

        assertEquals(1, second.moves.size)
        assertEquals(Stone.WHITE, second.nextStone)
    }

    @Test
    fun outOfRangeCellIsIgnored() {
        val state = HomeReducer.reduce(HomeUiState(), HomeMutation.StonePlaced(-1))
        val tooLarge = HomeReducer.reduce(state, HomeMutation.StonePlaced(BOARD_SIZE * BOARD_SIZE))

        assertTrue(state.moves.isEmpty())
        assertTrue(tooLarge.moves.isEmpty())
        assertEquals(Stone.BLACK, tooLarge.nextStone)
    }

    @Test
    fun undoReturnsTurnToTheRemovedStone() {
        val black = HomeReducer.reduce(HomeUiState(aiEnabled = false), HomeMutation.StonePlaced(112))
        val white = HomeReducer.reduce(black, HomeMutation.StonePlaced(113))

        val undone = HomeReducer.reduce(white, HomeMutation.MoveUndone)

        assertEquals(listOf(BoardMove(112, Stone.BLACK)), undone.moves)
        assertEquals(Stone.WHITE, undone.nextStone)
    }

    @Test
    fun aiModeUndoTakesBackBothSides() {
        var state = HomeUiState(aiEnabled = true, moves = emptyList())
        state = HomeReducer.reduce(state, HomeMutation.StonePlaced(112))
        state = HomeReducer.reduce(state, HomeMutation.AiMoveReady(gameId = 0, index = 0))
        state = HomeReducer.reduce(state, HomeMutation.StonePlaced(113))
        state = HomeReducer.reduce(state, HomeMutation.AiMoveReady(gameId = 0, index = 1))

        val undone = HomeReducer.reduce(state, HomeMutation.MoveUndone)

        assertEquals(listOf(BoardMove(112, Stone.BLACK), BoardMove(0, Stone.WHITE)), undone.moves)
        assertEquals(Stone.BLACK, undone.nextStone)
    }

    @Test
    fun playerCannotPlaceWhileAiIsThinking() {
        val state = HomeUiState(aiThinking = true)

        val after = HomeReducer.reduce(state, HomeMutation.StonePlaced(112))

        assertTrue(after.moves.isEmpty())
    }

    @Test
    fun playerCannotPlaceForAiSide() {
        val state = HomeUiState(
            aiEnabled = true,
            playerStone = Stone.WHITE,
            nextStone = Stone.BLACK,
        )

        val after = HomeReducer.reduce(state, HomeMutation.StonePlaced(112))

        assertTrue(after.moves.isEmpty())
    }

    @Test
    fun aiMoveReadyPlacesWhiteAndClearsThinking() {
        val state = HomeUiState(
            aiEnabled = true,
            aiThinking = true,
            nextStone = Stone.WHITE,
            moves = listOf(BoardMove(112, Stone.BLACK)),
        )

        val after = HomeReducer.reduce(state, HomeMutation.AiMoveReady(gameId = 0, index = 0))

        assertEquals(listOf(BoardMove(112, Stone.BLACK), BoardMove(0, Stone.WHITE)), after.moves)
        assertEquals(Stone.BLACK, after.nextStone)
        assertFalse(after.aiThinking)
    }

    @Test
    fun staleAiMoveIsIgnored() {
        val state = HomeUiState(aiThinking = true, gameId = 3)

        val after = HomeReducer.reduce(state, HomeMutation.AiMoveReady(gameId = 2, index = 5))

        assertTrue(after.moves.isEmpty())
        assertFalse(after.aiThinking)
    }

    @Test
    fun setupSelectionsUpdateLevelStoneAndOpponent() {
        var state = HomeReducer.reduce(HomeUiState(), HomeMutation.AiLevelSelected(AiLevel.HARD))
        assertEquals(AiLevel.HARD, state.aiLevel)
        assertTrue(state.aiEnabled)

        state = HomeReducer.reduce(state, HomeMutation.PlayerStoneSelected(Stone.WHITE))
        assertEquals(Stone.WHITE, state.playerStone)

        state = HomeReducer.reduce(state, HomeMutation.LocalGameSelected)
        assertFalse(state.aiEnabled)
    }

    @Test
    fun startingGameEntersBoardWithFreshState() {
        val setup = HomeUiState(
            stage = HomeStage.SETUP,
            moves = listOf(BoardMove(1, Stone.BLACK)),
            winner = Stone.BLACK,
            aiThinking = true,
            gameId = 4,
        )

        val started = HomeReducer.reduce(setup, HomeMutation.GameStarted)

        assertEquals(HomeStage.BOARD, started.stage)
        assertTrue(started.moves.isEmpty())
        assertEquals(Stone.BLACK, started.nextStone)
        assertNull(started.winner)
        assertFalse(started.aiThinking)
        assertEquals(5, started.gameId)
    }

    @Test
    fun returningToSetupLeavesTheBoard() {
        val state = HomeUiState(stage = HomeStage.BOARD, aiThinking = true, gameId = 2)

        val setup = HomeReducer.reduce(state, HomeMutation.SetupReturned)

        assertEquals(HomeStage.SETUP, setup.stage)
        assertFalse(setup.aiThinking)
        assertEquals(3, setup.gameId)
    }

    @Test
    fun stonesCannotBePlacedOnTheSetupScreen() {
        val setup = HomeUiState(stage = HomeStage.SETUP)

        val after = HomeReducer.reduce(setup, HomeMutation.StonePlaced(112))

        assertTrue(after.moves.isEmpty())
    }

    @Test
    fun aiFailureKeepsAiModeEnabled() {
        val state = HomeUiState(aiEnabled = true, aiThinking = true)

        val after = HomeReducer.reduce(
            state,
            HomeMutation.AiMoveFailed(AppError.Business(code = "ENGINE_INIT", message = "boom")),
        )

        assertTrue(after.aiEnabled)
        assertFalse(after.aiThinking)
        assertEquals(AppError.Business(code = "ENGINE_INIT", message = "boom"), after.error)
    }

    @Test
    fun undoOnEmptyBoardKeepsState() {
        val state = HomeReducer.reduce(HomeUiState(), HomeMutation.MoveUndone)

        assertTrue(state.moves.isEmpty())
        assertEquals(Stone.BLACK, state.nextStone)
    }

    @Test
    fun fiveInARowWinsAndHighlightsTheLine() {
        var state = HomeUiState(aiEnabled = false)
        // 黑在第一行连五，白在第二行铺子
        val blackRow = listOf(0, 1, 2, 3, 4)
        val whiteDump = listOf(BOARD_SIZE, BOARD_SIZE + 1, BOARD_SIZE + 2, BOARD_SIZE + 3)
        blackRow.forEachIndexed { index, cell ->
            state = HomeReducer.reduce(state, HomeMutation.StonePlaced(cell))
            if (index < whiteDump.size) {
                state = HomeReducer.reduce(state, HomeMutation.StonePlaced(whiteDump[index]))
            }
        }

        assertEquals(Stone.BLACK, state.winner)
        assertEquals(blackRow, state.winningLine)
        assertTrue(state.isFinished)
    }

    @Test
    fun movesAfterTheGameEndsAreIgnored() {
        var state = HomeUiState(aiEnabled = false)
        for (cell in 0 until 4) {
            state = HomeReducer.reduce(state, HomeMutation.StonePlaced(cell))
            state = HomeReducer.reduce(state, HomeMutation.StonePlaced(BOARD_SIZE + cell))
        }
        state = HomeReducer.reduce(state, HomeMutation.StonePlaced(4))

        val afterWin = HomeReducer.reduce(state, HomeMutation.StonePlaced(20))

        assertEquals(state.moves.size, afterWin.moves.size)
        assertEquals(state.winner, afterWin.winner)
    }

    @Test
    fun restartClearsBoardAndWinner() {
        var state = HomeReducer.reduce(HomeUiState(), HomeMutation.StonePlaced(112))
        state = HomeReducer.reduce(state, HomeMutation.StonePlaced(113))

        val restarted = HomeReducer.reduce(state, HomeMutation.GameRestarted)

        assertTrue(restarted.moves.isEmpty())
        assertNull(restarted.winner)
        assertTrue(restarted.winningLine.isEmpty())
        assertEquals(Stone.BLACK, restarted.nextStone)
    }

    @Test
    fun settingsPageVisibilityFollowsUserIntent() {
        val opened = HomeReducer.reduce(HomeUiState(), HomeMutation.SettingsOpened)
        assertTrue(opened.isSettingsOpen)

        val dismissed = HomeReducer.reduce(opened, HomeMutation.SettingsDismissed)
        assertFalse(dismissed.isSettingsOpen)
    }

    @Test
    fun themeLanguageAndNavigationComeFromTheRepository() {
        val themed = HomeReducer.reduce(HomeUiState(), HomeMutation.AppThemeLoaded(AppTheme.DARK))
        assertEquals(AppTheme.DARK, themed.appTheme)

        val translated = HomeReducer.reduce(
            themed,
            HomeMutation.AppLanguageLoaded(AppLanguage.ENGLISH),
        )
        assertEquals(AppLanguage.ENGLISH, translated.appLanguage)

        val styled = HomeReducer.reduce(
            translated,
            HomeMutation.NavigationStyleLoaded(NavigationStyle.LIQUID),
        )
        assertEquals(NavigationStyle.LIQUID, styled.navigationStyle)
    }

    @Test
    fun errorIsClearedByDismiss() {
        val state = HomeUiState(error = AppError.Unknown)

        assertNull(HomeReducer.reduce(state, HomeMutation.ErrorCleared).error)
    }

    @Test
    fun consumedEffectLeavesTheQueue() {
        val effect = PendingEffect(7, "key", EffectKind.MESSAGE, HomeUiEffect.ShowMessage(com.jasmine.core.ui.UiText.RawString("x")))
        val state = HomeUiState(pendingEffects = listOf(effect))

        val consumed = HomeReducer.reduce(state, HomeMutation.EffectConsumed(7))

        assertTrue(consumed.pendingEffects.isEmpty())
    }
}
