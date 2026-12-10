package com.jasmine.feature.home

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jasmine.core.common.AppError
import com.jasmine.core.common.AppResult
import com.jasmine.core.logger.Logger
import com.jasmine.core.ui.EffectKind
import com.jasmine.core.ui.EnqueueOutcome
import com.jasmine.core.ui.PendingEffect
import com.jasmine.core.ui.decideEffectEnqueue
import com.jasmine.domain.model.AppLanguage
import com.jasmine.domain.model.AppTheme
import com.jasmine.domain.model.EngineStone
import com.jasmine.domain.model.NavigationStyle
import com.jasmine.domain.repository.AppLanguageRepository
import com.jasmine.domain.repository.UiPreferencesRepository
import com.jasmine.domain.usecase.CheckForUpdateUseCase
import com.jasmine.domain.usecase.RequestAiMoveUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@HiltViewModel
internal class HomeViewModel @Inject constructor(
    private val uiPreferencesRepository: UiPreferencesRepository,
    private val appLanguageRepository: AppLanguageRepository,
    private val checkForUpdateUseCase: CheckForUpdateUseCase,
    private val requestAiMove: RequestAiMoveUseCase,
    private val logger: Logger,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        HomeUiState(
            currentVersion = checkForUpdateUseCase.currentVersionName(),
            stage = HomeStage.SETUP,
        ),
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val effectIds = AtomicLong()
    private var updateJob: Job? = null
    private var downloadJob: Job? = null

    /** 待安装的 APK 路径；界面取走并拉起安装器后置空。 */
    val pendingInstall = MutableStateFlow<String?>(null)

    init {
        // 上次留下的安装包在这里清掉：安装器读完就不会再用它了，留着只会一直占空间。
        // 放在 ViewModel 初始化而不是安装之后立刻删，避免安装器还没解析完文件就没了。
        checkForUpdateUseCase.clearDownloadedApks()
        // 语言由系统按应用保存，没有 Flow：启动时读一次，切换时 Activity 会重建
        dispatch(HomeMutation.AppLanguageLoaded(appLanguageRepository.current()))
        viewModelScope.launch {
            uiPreferencesRepository.navigationStyle.collect { style ->
                dispatch(HomeMutation.NavigationStyleLoaded(style))
            }
        }
        viewModelScope.launch {
            uiPreferencesRepository.appTheme.collect { theme ->
                dispatch(HomeMutation.AppThemeLoaded(theme))
            }
        }
    }

    @MainThread
    fun onEvent(event: HomeUiEvent) {
        when (event) {
            is HomeUiEvent.SelectAiLevel -> dispatch(HomeMutation.AiLevelSelected(event.level))
            is HomeUiEvent.SelectPlayerStone -> dispatch(HomeMutation.PlayerStoneSelected(event.stone))
            HomeUiEvent.SelectLocalGame -> dispatch(HomeMutation.LocalGameSelected)
            HomeUiEvent.StartGame -> {
                dispatch(HomeMutation.GameStarted)
                maybeStartAiTurn()
            }
            HomeUiEvent.ReturnToSetup -> dispatch(HomeMutation.SetupReturned)
            is HomeUiEvent.PlaceStone -> {
                dispatch(HomeMutation.StonePlaced(event.index))
                maybeStartAiTurn()
            }
            HomeUiEvent.Undo -> {
                dispatch(HomeMutation.MoveUndone)
                maybeStartAiTurn()
            }
            HomeUiEvent.Restart -> {
                dispatch(HomeMutation.GameRestarted)
                maybeStartAiTurn()
            }
            HomeUiEvent.OpenSettings -> dispatch(HomeMutation.SettingsOpened)
            HomeUiEvent.DismissSettings -> dispatch(HomeMutation.SettingsDismissed)
            is HomeUiEvent.SetNavigationStyle -> saveNavigationStyle(event.style)
            is HomeUiEvent.SetAppTheme -> saveAppTheme(event.theme)
            is HomeUiEvent.SetAppLanguage -> saveAppLanguage(event.language)
            HomeUiEvent.CheckForUpdate -> checkForUpdate()
            HomeUiEvent.DownloadUpdate -> downloadUpdate()
            HomeUiEvent.CancelUpdateDownload -> cancelDownload()
            is HomeUiEvent.InstallUpdate -> installUpdate(event.path)
            HomeUiEvent.DismissError -> dispatch(HomeMutation.ErrorCleared)
            HomeUiEvent.RecoverBlockedActions -> dispatch(HomeMutation.BlockedActionsRecovered)
            is HomeUiEvent.EffectHandleFailed -> logger.warn(
                "Effect handling failed: id=${event.id}, kind=${event.failure}",
            )
            is HomeUiEvent.EffectConsumed -> dispatch(HomeMutation.EffectConsumed(event.id))
        }
    }

    /**
     * 轮到引擎执子且开启人机时，向引擎请求一手。
     *
     * 引擎搜索在 IO 线程上同步执行；结果回来前棋盘保持“思考中”，并用 gameId 丢弃过期结果。
     * 玩家执白时黑棋由引擎先落，所以开局、悔棋、重开后都要检查一次是否轮到引擎。
     */
    private fun maybeStartAiTurn() {
        val state = uiState.value
        if (!state.aiEnabled || state.stage != HomeStage.BOARD || state.isFinished || state.aiThinking) return
        if (state.nextStone == state.playerStone) return

        val gameId = state.gameId
        val stones = state.moves.map { move ->
            EngineStone(
                x = move.index % BOARD_SIZE,
                y = move.index / BOARD_SIZE,
                black = move.stone == Stone.BLACK,
            )
        }
        dispatch(HomeMutation.AiSearchStarted)
        viewModelScope.launch {
            when (val result = requestAiMove(stones, state.aiLevel)) {
                is AppResult.Success -> {
                    val index = result.data.y * BOARD_SIZE + result.data.x
                    val latest = uiState.value
                    if (latest.gameId != gameId) return@launch
                    if (latest.moves.any { it.index == index }) {
                        dispatch(
                            HomeMutation.AiMoveFailed(
                                AppError.Business(
                                    code = "ENGINE_INVALID_MOVE",
                                    message = "引擎返回了已占用的点",
                                ),
                            ),
                        )
                    } else {
                        dispatch(HomeMutation.AiMoveReady(gameId, index))
                    }
                }
                is AppResult.Failure -> dispatch(HomeMutation.AiMoveFailed(result.error))
            }
        }
    }

    /**
     * 语言写进系统后 AppCompat 会重建 Activity；重建前先把选择写进状态，
     * 避免重建期间设置页短暂显示旧选项。
     */
    private fun saveAppLanguage(language: AppLanguage) {
        dispatch(HomeMutation.AppLanguageLoaded(language))
        appLanguageRepository.set(language)
    }

    /** 主题同样由仓库 Flow 回灌：写入成功后应用根结点会整体换肤。 */
    private fun saveAppTheme(theme: AppTheme) {
        viewModelScope.launch {
            when (val result = uiPreferencesRepository.saveAppTheme(theme)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> enqueueEffect(
                    key = "home.appTheme.failure",
                    effect = HomeUiEffect.ShowMessage(result.error.toHomeUiText()),
                )
            }
        }
    }

    /**
     * 样式由仓库的 Flow 回灌到 state，所以这里不本地改状态：写入成功后会自然刷新，
     * 写入失败时界面保持旧样式并提示。
     */
    private fun saveNavigationStyle(style: NavigationStyle) {
        viewModelScope.launch {
            when (val result = uiPreferencesRepository.saveNavigationStyle(style)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> enqueueEffect(
                    key = "home.navigationStyle.failure",
                    effect = HomeUiEffect.ShowMessage(result.error.toHomeUiText()),
                )
            }
        }
    }

    /** 查一次更新：结果分「已是最新」「有新版本」「失败」三档，失败留在页面上可重试。 */
    private fun checkForUpdate() {
        if (updateJob?.isActive == true) return
        // 每次开始检查前清一次旧安装包：上一个版本的包留着没用，也不能让它在安装器读的时候消失
        checkForUpdateUseCase.clearDownloadedApks()
        dispatch(HomeMutation.UpdateCheckStarted)
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            when (val result = checkForUpdateUseCase()) {
                is AppResult.Success -> dispatch(HomeMutation.UpdateCheckSucceeded(result.data))
                is AppResult.Failure -> dispatch(HomeMutation.UpdateCheckFailed(result.error))
            }
        }
        updateJob = job
        job.start()
    }

    /** 下载新版本的安装包；进度直接写进状态，界面按百分比画进度条。 */
    private fun downloadUpdate() {
        if (downloadJob?.isActive == true) return
        val info = (uiState.value.updateCheck as? UpdateCheckUi.Available)?.info ?: return
        dispatch(HomeMutation.UpdateDownloadStarted)
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = checkForUpdateUseCase.download(info) { downloaded, total ->
                    dispatch(HomeMutation.UpdateDownloadProgress(downloaded, total))
                }
                when (result) {
                    is AppResult.Success -> dispatch(HomeMutation.UpdateDownloadSucceeded(result.data))
                    is AppResult.Failure -> dispatch(HomeMutation.UpdateDownloadFailed(result.error))
                }
            } catch (cancelled: CancellationException) {
                // 用户取消：下载器已删掉半截文件，这里只把界面收回可下载状态
                dispatch(HomeMutation.UpdateDownloadCancelled)
                throw cancelled
            }
        }
        downloadJob = job
        job.start()
    }

    /**
     * 取消下载：直接取消协程，下载器会把半截文件删掉并把状态归位。
     *
     * 不在这里手动改状态——取消是异步收尾的，等下载协程的 finally 统一处理，
     * 免得界面先回到「可下载」而后台还在写盘。
     */
    private fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    /**
     * 把下好的安装包交给系统安装器。
     *
     * 安装弹窗必须由 Activity 拉起来，所以这里只把路径交给界面层，权限（未知来源安装）
     * 由系统自己询问用户，应用不做额外拦截。
     */
    private fun installUpdate(path: String) {
        pendingInstall.value = path
    }

    /**
     * 界面处理完安装请求后清空，避免旋屏时重复拉起安装器。
     *
     * 这里**不删**安装包：安装器才刚拿到 content:// 地址，文件要等它读完才能删。
     * 清理留给下次检查更新时的过期清扫，见 [CheckForUpdateUseCase.clearDownloadedApks]。
     */
    fun onInstallHandled() {
        pendingInstall.value = null
        dispatch(HomeMutation.UpdateDownloadCancelled)
    }

    @MainThread
    private fun enqueueEffect(key: String, effect: HomeUiEffect) {
        val pending = PendingEffect(effectIds.getAndIncrement(), key, EffectKind.MESSAGE, effect)
        var outcome: EnqueueOutcome? = null
        writeState { state ->
            val decision = decideEffectEnqueue(state.pendingEffects, state.blockedActions, pending)
            outcome = decision.outcome
            state.copy(
                pendingEffects = decision.effects,
                blockedActions = decision.blockedActions,
                effectRecoveryRequired = decision.outcome == EnqueueOutcome.ACTION_BLOCKED ||
                    decision.outcome == EnqueueOutcome.ACTION_OVERFLOW,
            )
        }
        when (outcome) {
            EnqueueOutcome.MESSAGE_REJECTED ->
                logger.warn("Pending message rejected because the effect queue is full: $key")
            EnqueueOutcome.ACTION_BLOCKED, EnqueueOutcome.ACTION_OVERFLOW ->
                logger.error("Pending action blocked because the effect queue is full: $key")
            EnqueueOutcome.ENQUEUED, EnqueueOutcome.MERGED, null -> Unit
        }
    }

    private inline fun writeState(transform: (HomeUiState) -> HomeUiState) {
        _uiState.update(transform)
    }

    private fun dispatch(mutation: HomeMutation) {
        writeState { HomeReducer.reduce(it, mutation) }
    }
}
