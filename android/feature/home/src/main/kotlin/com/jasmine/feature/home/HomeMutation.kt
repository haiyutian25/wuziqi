package com.jasmine.feature.home

import com.jasmine.core.common.AppError
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.AppLanguage
import com.jasmine.domain.model.AppTheme
import com.jasmine.domain.model.AppUpdateInfo
import com.jasmine.domain.model.NavigationStyle

internal sealed interface HomeMutation {
    data class StonePlaced(val index: Int) : HomeMutation
    data object MoveUndone : HomeMutation
    data object GameRestarted : HomeMutation
    data class AiLevelSelected(val level: AiLevel) : HomeMutation
    data class PlayerStoneSelected(val stone: Stone) : HomeMutation
    data object LocalGameSelected : HomeMutation
    data object GameStarted : HomeMutation
    data object SetupReturned : HomeMutation
    data object AiSearchStarted : HomeMutation
    data class AiMoveReady(val gameId: Long, val index: Int) : HomeMutation
    data class AiMoveFailed(val error: AppError) : HomeMutation
    data class NavigationStyleLoaded(val style: NavigationStyle) : HomeMutation
    data class AppThemeLoaded(val theme: AppTheme) : HomeMutation
    data class AppLanguageLoaded(val language: AppLanguage) : HomeMutation
    data object UpdateCheckStarted : HomeMutation
    data class UpdateCheckSucceeded(val info: AppUpdateInfo) : HomeMutation
    data class UpdateCheckFailed(val error: AppError) : HomeMutation
    data object UpdateDownloadStarted : HomeMutation
    data class UpdateDownloadProgress(
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : HomeMutation
    data class UpdateDownloadSucceeded(val path: String) : HomeMutation
    data class UpdateDownloadFailed(val error: AppError) : HomeMutation
    data object UpdateDownloadCancelled : HomeMutation
    data object SettingsOpened : HomeMutation
    data object SettingsDismissed : HomeMutation
    data object ErrorCleared : HomeMutation
    data class EffectConsumed(val id: Long) : HomeMutation
    data object BlockedActionsRecovered : HomeMutation
}
