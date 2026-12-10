package com.jasmine.feature.home

import com.jasmine.core.common.AppError
import com.jasmine.core.ui.EffectHandleFailure
import com.jasmine.core.ui.PendingEffect
import com.jasmine.core.ui.UiText
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.AppLanguage
import com.jasmine.domain.model.AppTheme
import com.jasmine.domain.model.AppUpdateInfo
import com.jasmine.domain.model.NavigationStyle

/** 棋盘边长。先固定 15 路，后续做多尺寸时再进状态。 */
internal const val BOARD_SIZE = 15

internal enum class Stone { BLACK, WHITE;
    fun other(): Stone = if (this == BLACK) WHITE else BLACK
}

/** 主界面（选对手与执子）还是棋盘页。 */
internal enum class HomeStage { SETUP, BOARD }

/** 棋盘上的一手棋；index = y * BOARD_SIZE + x。 */
internal data class BoardMove(val index: Int, val stone: Stone)

internal data class HomeUiState(
    val moves: List<BoardMove> = emptyList(),
    val nextStone: Stone = Stone.BLACK,
    /** 非空表示对局结束。 */
    val winner: Stone? = null,
    /** 获胜连线上的格子下标，用于高亮；空列表表示没有连线。 */
    val winningLine: List<Int> = emptyList(),
    /** 主界面还是棋盘页；ViewModel 从主界面开始。 */
    val stage: HomeStage = HomeStage.BOARD,
    /** 是否开启人机对战；关闭时为本地双人。 */
    val aiEnabled: Boolean = true,
    val aiLevel: AiLevel = AiLevel.NORMAL,
    /** 玩家执子；黑棋先手、白棋后手，AI 执另一色。 */
    val playerStone: Stone = Stone.BLACK,
    /** 引擎正在思考：棋盘禁点，状态条显示进度。 */
    val aiThinking: Boolean = false,
    /** 每次重开/悔棋递增，用来丢弃过期的引擎结果。 */
    val gameId: Long = 0,
    val isSettingsOpen: Boolean = false,
    val navigationStyle: NavigationStyle = NavigationStyle.SPRING,
    val appTheme: AppTheme = AppTheme.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    /** 已安装版本名，检查更新页把它显示出来。 */
    val currentVersion: String = "",
    val updateCheck: UpdateCheckUi = UpdateCheckUi.Idle,
    val updateInstall: UpdateInstallUi = UpdateInstallUi.Idle,
    val error: AppError? = null,
    val pendingEffects: List<PendingEffect<HomeUiEffect>> = emptyList(),
    val blockedActions: List<PendingEffect<HomeUiEffect>> = emptyList(),
    val effectRecoveryRequired: Boolean = false,
) {
    val isFinished: Boolean get() = winner != null

    /** 引擎执子：玩家执黑时 AI 执白，反之亦然。 */
    val aiStone: Stone get() = playerStone.other()

    val stoneAt: Map<Int, Stone>
        get() = moves.associate { it.index to it.stone }

    val lastMove: BoardMove? get() = moves.lastOrNull()
}

/** 检查更新页的状态：查到的结果 + 下载安装的进度，两者独立。 */
internal sealed interface UpdateCheckUi {
    /** 还没查过。 */
    data object Idle : UpdateCheckUi

    data object Checking : UpdateCheckUi

    /** 发布页上没有比当前版本更新的版本。 */
    data object UpToDate : UpdateCheckUi

    data class Available(val info: AppUpdateInfo) : UpdateCheckUi

    data class Failed(val error: AppError) : UpdateCheckUi
}

/** 下载与安装的阶段，只在「发现新版本」之后有意义。 */
internal sealed interface UpdateInstallUi {
    /** 还没有开始下载。 */
    data object Idle : UpdateInstallUi

    data class Downloading(val downloadedBytes: Long, val totalBytes: Long?) : UpdateInstallUi

    /** 已经下好，等待用户点安装。 */
    data class Ready(val path: String) : UpdateInstallUi

    data class Failed(val error: AppError) : UpdateInstallUi
}

internal sealed interface HomeUiEvent {
    /** 主界面选对手：难度档，同时开启人机。 */
    data class SelectAiLevel(val level: AiLevel) : HomeUiEvent
    /** 主界面选执子：黑棋先手，白棋后手。 */
    data class SelectPlayerStone(val stone: Stone) : HomeUiEvent
    /** 主界面选本地双人。 */
    data object SelectLocalGame : HomeUiEvent
    /** 主界面点开始对局，进入棋盘。 */
    data object StartGame : HomeUiEvent
    /** 从棋盘退回主界面。 */
    data object ReturnToSetup : HomeUiEvent
    /** 在棋盘格点落子；已占用或对局已结束时由 Reducer 忽略。 */
    data class PlaceStone(val index: Int) : HomeUiEvent
    data object Undo : HomeUiEvent
    data object Restart : HomeUiEvent
    data object OpenSettings : HomeUiEvent
    data object DismissSettings : HomeUiEvent
    data class SetNavigationStyle(val style: NavigationStyle) : HomeUiEvent
    data class SetAppTheme(val theme: AppTheme) : HomeUiEvent
    data class SetAppLanguage(val language: AppLanguage) : HomeUiEvent
    data object CheckForUpdate : HomeUiEvent
    data object DownloadUpdate : HomeUiEvent
    /** 取消正在进行的下载；半截文件由下载器一并删掉。 */
    data object CancelUpdateDownload : HomeUiEvent
    data class InstallUpdate(val path: String) : HomeUiEvent
    data object DismissError : HomeUiEvent
    data object RecoverBlockedActions : HomeUiEvent
    data class EffectHandleFailed(val id: Long, val failure: EffectHandleFailure) : HomeUiEvent
    data class EffectConsumed(val id: Long) : HomeUiEvent
}

internal sealed interface HomeUiEffect {
    data class ShowMessage(val text: UiText) : HomeUiEffect
}
