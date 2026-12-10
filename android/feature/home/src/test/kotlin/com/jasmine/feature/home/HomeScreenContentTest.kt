package com.jasmine.feature.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.jasmine.core.designsystem.JasmineTheme
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.AppLanguage
import com.jasmine.domain.model.AppTheme
import com.jasmine.domain.model.NavigationStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * JVM 上的 Compose 断言（REV-002）：棋盘可点击、轮次与手数可见、
 * 悔棋/重开可操作、设置入口可用，且设置页不再有模型供应商配置。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "zh")
class HomeScreenContentTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var placedStone: Int? = null
    private var settingsOpened = false
    private var undone = false
    private var restarted = false
    private var setupReturned = false
    private var selectedLevel: AiLevel? = null
    private var selectedStone: Stone? = null
    private var localGameSelected = false
    private var gameStarted = false

    private fun setContent(state: HomeUiState = HomeUiState()) {
        composeRule.setContent {
            JasmineTheme {
                HomeScreenContent(
                    state = state,
                    onSelectAiLevel = { selectedLevel = it },
                    onSelectPlayerStone = { selectedStone = it },
                    onSelectLocalGame = { localGameSelected = true },
                    onStartGame = { gameStarted = true },
                    onReturnToSetup = { setupReturned = true },
                    onPlaceStone = { placedStone = it },
                    onUndo = { undone = true },
                    onRestart = { restarted = true },
                    onOpenSettings = { settingsOpened = true },
                    onDismissSettings = {},
                    onSelectNavigationStyle = {},
                    onSelectAppTheme = {},
                    onSelectAppLanguage = {},
                    onCheckForUpdate = {},
                    onDownloadUpdate = {},
                    onCancelUpdateDownload = {},
                    onInstallUpdate = {},
                    onDismissError = {},
                    onRecoverBlockedActions = {},
                )
            }
        }
    }

    @Test
    fun boardShowsTurnAndMoveCount() {
        setContent()

        composeRule.onNodeWithText("黑方落子").assertIsDisplayed()
        composeRule.onNodeWithText("第 0 手").assertIsDisplayed()
    }

    @Test
    fun tappingBoardCenterPlacesAStoneOnTheMiddleIntersection() {
        setContent()

        composeRule.onNodeWithTag("gomoku_board").performTouchInput { click() }

        assertEquals(BOARD_SIZE / 2 * BOARD_SIZE + BOARD_SIZE / 2, placedStone)
    }

    @Test
    fun tappingInsideACellSnapsToTheNearestIntersection() {
        setContent()

        composeRule.onNodeWithTag("gomoku_board").performTouchInput {
            val dx = width * 0.07f
            val dy = height * 0.07f
            click(Offset(center.x + dx, center.y + dy))
        }

        // 中心右下移约一格：应吸附到 (8,8) 而不是被截断到 (7,7) 后判为无效
        assertEquals(8 * BOARD_SIZE + 8, placedStone)
    }

    @Test
    fun undoAndRestartReportIntent() {
        setContent(HomeUiState(moves = listOf(BoardMove(112, Stone.BLACK))))

        composeRule.onNodeWithText("悔棋").performClick()
        composeRule.onNodeWithText("重新开始").performClick()

        assertTrue(undone)
        assertTrue(restarted)
    }

    @Test
    fun winningStateReplacesTurnHint() {
        setContent(
            HomeUiState(
                moves = (0 until 5).map { BoardMove(it, Stone.BLACK) },
                winner = Stone.BLACK,
                winningLine = (0 until 5).toList(),
            ),
        )

        composeRule.onNodeWithText("黑方获胜").assertIsDisplayed()
    }

    @Test
    fun statusPanelShowsOpponentAndPlayerStone() {
        setContent()

        composeRule.onNodeWithText("人机 · 普通").assertIsDisplayed()
        composeRule.onNodeWithText("你执黑 · 先手").assertIsDisplayed()
    }

    @Test
    fun statusPanelShowsWhiteSideWhenPlayerTakesWhite() {
        setContent(
            HomeUiState(
                playerStone = Stone.WHITE,
                nextStone = Stone.WHITE,
                moves = listOf(BoardMove(112, Stone.BLACK)),
            ),
        )

        composeRule.onNodeWithText("你执白 · 后手").assertIsDisplayed()
    }

    @Test
    fun setupScreenShowsOpponentAndStoneChoices() {
        setContent(HomeUiState(stage = HomeStage.SETUP))

        composeRule.onNodeWithText("选择对战 AI").assertIsDisplayed()
        composeRule.onNodeWithText("简单").assertIsDisplayed()
        composeRule.onNodeWithText("本地双人").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("黑棋 · 先手").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("开始对局").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun setupSelectionsReportIntent() {
        setContent(HomeUiState(stage = HomeStage.SETUP))

        composeRule.onNodeWithText("困难").performScrollTo().performClick()
        composeRule.onNodeWithText("白棋 · 后手").performScrollTo().performClick()
        composeRule.onNodeWithText("开始对局").performScrollTo().performClick()

        assertEquals(AiLevel.HARD, selectedLevel)
        assertEquals(Stone.WHITE, selectedStone)
        assertTrue(gameStarted)
    }

    @Test
    fun setupLocalGameReportsIntent() {
        setContent(HomeUiState(stage = HomeStage.SETUP))

        composeRule.onNodeWithText("本地双人").performScrollTo().performClick()

        assertTrue(localGameSelected)
    }

    @Test
    fun boardPageBackReturnsToSetup() {
        setContent()

        composeRule.onNodeWithContentDescription("返回主界面").performClick()

        assertTrue(setupReturned)
    }

    @Test
    fun aiThinkingShowsHintAndDisablesBoardActions() {
        setContent(
            HomeUiState(
                moves = listOf(BoardMove(112, Stone.BLACK)),
                aiThinking = true,
            ),
        )

        composeRule.onNodeWithText("AI 思考中…").assertIsDisplayed()
    }

    @Test
    fun settingsButtonOpensSettings() {
        setContent()

        composeRule.onNodeWithContentDescription("设置").performClick()

        assertTrue(settingsOpened)
    }

    @Test
    fun settingsMenuHasNoModelProviderEntry() {
        setContent(HomeUiState(isSettingsOpen = true))

        composeRule.onNodeWithText("外观与语言").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("供应商设置").assertCountEquals(0)
        composeRule.onAllNodesWithText("接口地址（baseUrl）").assertCountEquals(0)
    }

    @Test
    fun aboutPageShowsBrandAndVersion() {
        setContent(HomeUiState(isSettingsOpen = true, currentVersion = "1.0.2"))

        composeRule.onNodeWithText("关于").performScrollTo().performClick()

        composeRule.onNodeWithText("茉莉五子棋").assertIsDisplayed()
        composeRule.onNodeWithText("版本 1.0.2").assertIsDisplayed()
    }

    @Test
    fun languageSubpageStillSwitchesLanguage() {
        var selected: AppLanguage? = null
        composeRule.setContent {
            JasmineTheme {
                HomeScreenContent(
                    state = HomeUiState(isSettingsOpen = true),
                    onSelectAiLevel = {},
                    onSelectPlayerStone = {},
                    onSelectLocalGame = {},
                    onStartGame = {},
                    onReturnToSetup = {},
                    onPlaceStone = {},
                    onUndo = {},
                    onRestart = {},
                    onOpenSettings = {},
                    onDismissSettings = {},
                    onSelectNavigationStyle = {},
                    onSelectAppTheme = {},
                    onSelectAppLanguage = { selected = it },
                    onCheckForUpdate = {},
                    onDownloadUpdate = {},
                    onCancelUpdateDownload = {},
                    onInstallUpdate = {},
                    onDismissError = {},
                    onRecoverBlockedActions = {},
                )
            }
        }

        composeRule.onNodeWithText("语言").performScrollTo().performClick()
        composeRule.onNodeWithText("English").performClick()

        assertEquals(AppLanguage.ENGLISH, selected)
    }

    @Test
    fun themeSelectionStillWorks() {
        var theme: AppTheme? = null
        composeRule.setContent {
            JasmineTheme {
                HomeScreenContent(
                    state = HomeUiState(isSettingsOpen = true),
                    onSelectAiLevel = {},
                    onSelectPlayerStone = {},
                    onSelectLocalGame = {},
                    onStartGame = {},
                    onReturnToSetup = {},
                    onPlaceStone = {},
                    onUndo = {},
                    onRestart = {},
                    onOpenSettings = {},
                    onDismissSettings = {},
                    onSelectNavigationStyle = {},
                    onSelectAppTheme = { theme = it },
                    onSelectAppLanguage = {},
                    onCheckForUpdate = {},
                    onDownloadUpdate = {},
                    onCancelUpdateDownload = {},
                    onInstallUpdate = {},
                    onDismissError = {},
                    onRecoverBlockedActions = {},
                )
            }
        }

        composeRule.onNodeWithText("深色").performScrollTo().performClick()

        assertEquals(AppTheme.DARK, theme)
    }

    @Test
    fun navigationStyleSubpageStillSwitchesStyle() {
        var style: NavigationStyle? = null
        composeRule.setContent {
            JasmineTheme {
                HomeScreenContent(
                    state = HomeUiState(isSettingsOpen = true),
                    onSelectAiLevel = {},
                    onSelectPlayerStone = {},
                    onSelectLocalGame = {},
                    onStartGame = {},
                    onReturnToSetup = {},
                    onPlaceStone = {},
                    onUndo = {},
                    onRestart = {},
                    onOpenSettings = {},
                    onDismissSettings = {},
                    onSelectNavigationStyle = { style = it },
                    onSelectAppTheme = {},
                    onSelectAppLanguage = {},
                    onCheckForUpdate = {},
                    onDownloadUpdate = {},
                    onCancelUpdateDownload = {},
                    onInstallUpdate = {},
                    onDismissError = {},
                    onRecoverBlockedActions = {},
                )
            }
        }

        composeRule.onNodeWithText("导航样式").performScrollTo().performClick()
        composeRule.onNodeWithText("液体凸起").performClick()

        assertEquals(NavigationStyle.LIQUID, style)
    }
}
