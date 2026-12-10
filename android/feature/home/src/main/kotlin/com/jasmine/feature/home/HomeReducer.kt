package com.jasmine.feature.home

import com.jasmine.core.ui.EnqueueOutcome
import com.jasmine.core.ui.recoverBlockedActions

internal object HomeReducer {
    fun reduce(state: HomeUiState, mutation: HomeMutation): HomeUiState = when (mutation) {
        is HomeMutation.StonePlaced -> placePlayerStone(state, mutation.index)
        HomeMutation.MoveUndone -> undo(state)
        HomeMutation.GameRestarted -> state.copy(
            moves = emptyList(),
            nextStone = Stone.BLACK,
            winner = null,
            winningLine = emptyList(),
            aiThinking = false,
            error = null,
            gameId = state.gameId + 1,
        )
        is HomeMutation.AiLevelSelected -> state.copy(aiEnabled = true, aiLevel = mutation.level)
        is HomeMutation.PlayerStoneSelected -> state.copy(playerStone = mutation.stone)
        HomeMutation.LocalGameSelected -> state.copy(aiEnabled = false, aiThinking = false)
        HomeMutation.GameStarted -> state.copy(
            stage = HomeStage.BOARD,
            moves = emptyList(),
            nextStone = Stone.BLACK,
            winner = null,
            winningLine = emptyList(),
            aiThinking = false,
            error = null,
            gameId = state.gameId + 1,
        )
        HomeMutation.SetupReturned -> state.copy(
            stage = HomeStage.SETUP,
            aiThinking = false,
            error = null,
            gameId = state.gameId + 1,
        )
        HomeMutation.AiSearchStarted -> state.copy(aiThinking = true, error = null)
        is HomeMutation.AiMoveReady -> applyAiMove(state, mutation)
        is HomeMutation.AiMoveFailed -> state.copy(
            aiThinking = false,
            error = mutation.error,
        )
        is HomeMutation.NavigationStyleLoaded -> state.copy(navigationStyle = mutation.style)
        is HomeMutation.AppThemeLoaded -> state.copy(appTheme = mutation.theme)
        is HomeMutation.AppLanguageLoaded -> state.copy(appLanguage = mutation.language)
        HomeMutation.UpdateCheckStarted -> state.copy(updateCheck = UpdateCheckUi.Checking)
        is HomeMutation.UpdateCheckSucceeded -> state.copy(
            updateCheck = if (mutation.info.hasUpdate) {
                UpdateCheckUi.Available(mutation.info)
            } else {
                UpdateCheckUi.UpToDate
            },
        )
        is HomeMutation.UpdateCheckFailed -> state.copy(
            updateCheck = UpdateCheckUi.Failed(mutation.error),
        )
        HomeMutation.UpdateDownloadStarted -> state.copy(
            updateInstall = UpdateInstallUi.Downloading(0, null),
        )
        is HomeMutation.UpdateDownloadProgress -> state.copy(
            updateInstall = UpdateInstallUi.Downloading(
                mutation.downloadedBytes,
                mutation.totalBytes,
            ),
        )
        is HomeMutation.UpdateDownloadSucceeded -> state.copy(
            updateInstall = UpdateInstallUi.Ready(mutation.path),
        )
        is HomeMutation.UpdateDownloadFailed -> state.copy(
            updateInstall = UpdateInstallUi.Failed(mutation.error),
        )
        HomeMutation.UpdateDownloadCancelled -> state.copy(updateInstall = UpdateInstallUi.Idle)
        HomeMutation.SettingsOpened -> state.copy(isSettingsOpen = true)
        HomeMutation.SettingsDismissed -> state.copy(isSettingsOpen = false)
        HomeMutation.ErrorCleared -> state.copy(error = null)
        is HomeMutation.EffectConsumed -> state.copy(
            pendingEffects = state.pendingEffects.filterNot { it.id == mutation.id },
        )
        HomeMutation.BlockedActionsRecovered -> {
            val decision = recoverBlockedActions(state.pendingEffects, state.blockedActions)
            state.copy(
                pendingEffects = decision.effects,
                blockedActions = decision.blockedActions,
                effectRecoveryRequired = decision.outcome == EnqueueOutcome.ACTION_BLOCKED,
            )
        }
    }

    /** 玩家落子：只在棋盘页、非引擎思考中、且轮到玩家执子时生效。 */
    private fun placePlayerStone(state: HomeUiState, index: Int): HomeUiState {
        if (state.stage != HomeStage.BOARD) return state
        if (state.aiThinking) return state
        if (state.aiEnabled && state.nextStone != state.playerStone) return state
        return place(state, index)
    }

    private fun applyAiMove(state: HomeUiState, mutation: HomeMutation.AiMoveReady): HomeUiState {
        val cleared = state.copy(aiThinking = false)
        if (mutation.gameId != state.gameId) return cleared
        return place(cleared, mutation.index)
    }

    /** 落子：已结束、越界或格点已被占用时保持原状态。 */
    private fun place(state: HomeUiState, index: Int): HomeUiState {
        if (state.isFinished) return state
        if (index !in 0 until BOARD_SIZE * BOARD_SIZE) return state
        if (state.moves.any { it.index == index }) return state

        val stone = state.nextStone
        val moves = state.moves + BoardMove(index, stone)
        val line = winningLine(moves, index, stone)
        return state.copy(
            moves = moves,
            nextStone = stone.other(),
            winner = if (line.isEmpty()) null else stone,
            winningLine = line,
        )
    }

    /** 悔棋：人机模式一次退两手（AI + 玩家），双人退一手。 */
    private fun undo(state: HomeUiState): HomeUiState {
        if (state.stage != HomeStage.BOARD) return state
        if (state.aiThinking) return state
        if (state.moves.isEmpty()) return state
        val count = if (state.aiEnabled && state.moves.size >= 2) 2 else 1
        val remaining = state.moves.dropLast(count)
        return state.copy(
            moves = remaining,
            nextStone = remaining.lastOrNull()?.stone?.other() ?: Stone.BLACK,
            winner = null,
            winningLine = emptyList(),
            aiThinking = false,
            gameId = state.gameId + 1,
        )
    }

    /** 以最后一手为中心向四个方向延伸，长度达到 5 即胜。 */
    private fun winningLine(moves: List<BoardMove>, index: Int, stone: Stone): List<Int> {
        val occupied = moves.associate { it.index to it.stone }
        val x = index % BOARD_SIZE
        val y = index / BOARD_SIZE

        for ((dx, dy) in DIRECTIONS) {
            val line = mutableListOf(index)
            for (sign in intArrayOf(-1, 1)) {
                var cx = x + dx * sign
                var cy = y + dy * sign
                while (cx in 0 until BOARD_SIZE && cy in 0 until BOARD_SIZE) {
                    val cell = cy * BOARD_SIZE + cx
                    if (occupied[cell] != stone) break
                    if (sign < 0) line.add(0, cell) else line.add(cell)
                    cx += dx * sign
                    cy += dy * sign
                }
            }
            if (line.size >= 5) return line
        }
        return emptyList()
    }

    private val DIRECTIONS = arrayOf(1 to 0, 0 to 1, 1 to 1, 1 to -1)
}
