package com.jasmine.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jasmine.core.designsystem.JasmineTheme
import com.jasmine.core.designsystem.floating.FloatingActionItem
import com.jasmine.core.designsystem.floating.FloatingTopBar
import com.jasmine.core.designsystem.floating.FloatingTopBarStyle
import com.jasmine.core.ui.asString
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.AppLanguage
import com.jasmine.domain.model.AppTheme
import com.jasmine.domain.model.NavigationStyle
import kotlin.math.min
import kotlin.math.roundToInt

/** 顶部悬浮按钮的统一外观：浅色面板 + 轻阴影，棋盘页与设置页共用。 */
@Composable
internal fun surfaceFloatingStyle(): FloatingTopBarStyle = FloatingTopBarStyle(
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
    contentColor = MaterialTheme.colorScheme.onSurface,
    elevation = 6.dp,
)

@Composable
internal fun HomeScreenContent(
    state: HomeUiState,
    onSelectAiLevel: (AiLevel) -> Unit,
    onSelectPlayerStone: (Stone) -> Unit,
    onSelectLocalGame: () -> Unit,
    onStartGame: () -> Unit,
    onReturnToSetup: () -> Unit,
    onPlaceStone: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onSelectNavigationStyle: (NavigationStyle) -> Unit,
    onSelectAppTheme: (AppTheme) -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onCheckForUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onInstallUpdate: (String) -> Unit,
    onDismissError: () -> Unit,
    onRecoverBlockedActions: () -> Unit,
) {
    if (state.isSettingsOpen) {
        SettingsRoute(
            state = state,
            onBack = onDismissSettings,
            onSelectNavigationStyle = onSelectNavigationStyle,
            onSelectAppTheme = onSelectAppTheme,
            onSelectAppLanguage = onSelectAppLanguage,
            onCheckForUpdate = onCheckForUpdate,
            onDownloadUpdate = onDownloadUpdate,
            onCancelUpdateDownload = onCancelUpdateDownload,
            onInstallUpdate = onInstallUpdate,
        )
        return
    }

    if (state.stage == HomeStage.SETUP) {
        SetupContent(
            state = state,
            onSelectAiLevel = onSelectAiLevel,
            onSelectPlayerStone = onSelectPlayerStone,
            onSelectLocalGame = onSelectLocalGame,
            onStartGame = onStartGame,
            onOpenSettings = onOpenSettings,
            onDismissError = onDismissError,
        )
        return
    }

    val context = LocalContext.current

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp),
        ) {
            if (state.effectRecoveryRequired) {
                RecoveryBanner(onRecoverBlockedActions)
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                // 状态条跟在棋盘下方，整组垂直居中；棋盘保持正方形
                val side = min(maxWidth.value, (maxHeight - StatusPanelReserve).value)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GameBoard(
                        state = state,
                        onPlaceStone = onPlaceStone,
                        modifier = Modifier.size(side.dp),
                    )
                    GameStatusPanel(
                        state = state,
                        onUndo = onUndo,
                        onRestart = onRestart,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .width(side.dp),
                    )
                }
            }
        }

        FloatingTopBar(
            items = listOf(
                FloatingActionItem(
                    id = "back",
                    contentDescription = stringResource(R.string.setup_back),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onReturnToSetup,
                ),
                FloatingActionItem(
                    id = "settings",
                    contentDescription = stringResource(R.string.settings_title),
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings,
                ),
            ),
            modifier = Modifier.align(Alignment.TopEnd),
            style = surfaceFloatingStyle(),
        )

        state.error?.let { error ->
            ErrorBanner(
                message = error.toHomeUiText().asString(context),
                onDismiss = onDismissError,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * 主界面：先选对手（四档 AI 或本地双人），再选执黑/执白，最后点「开始对局」。
 *
 * 五子棋黑先白后，所以执黑即先手、执白即后手；执白时由引擎先落子。
 */
@Composable
private fun SetupContent(
    state: HomeUiState,
    onSelectAiLevel: (AiLevel) -> Unit,
    onSelectPlayerStone: (Stone) -> Unit,
    onSelectLocalGame: () -> Unit,
    onStartGame: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        // 与设置页一致：用主题默认背景，卡片才像浮在页面上
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(32.dp))
            Text(
                text = stringResource(R.string.setup_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.setup_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.setup_section_ai),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            AiLevel.entries.forEach { level ->
                SetupOption(
                    title = stringResource(level.titleRes()),
                    description = stringResource(level.descriptionRes()),
                    selected = state.aiEnabled && state.aiLevel == level,
                    onClick = { onSelectAiLevel(level) },
                )
                Spacer(Modifier.height(8.dp))
            }
            SetupOption(
                title = stringResource(R.string.setup_local),
                description = stringResource(R.string.setup_local_desc),
                selected = !state.aiEnabled,
                onClick = onSelectLocalGame,
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.setup_section_stone),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StoneOption(
                    stone = Stone.BLACK,
                    title = stringResource(R.string.setup_stone_black),
                    selected = state.aiEnabled && state.playerStone == Stone.BLACK,
                    enabled = state.aiEnabled,
                    onClick = { onSelectPlayerStone(Stone.BLACK) },
                    modifier = Modifier.weight(1f),
                )
                StoneOption(
                    stone = Stone.WHITE,
                    title = stringResource(R.string.setup_stone_white),
                    selected = state.aiEnabled && state.playerStone == Stone.WHITE,
                    enabled = state.aiEnabled,
                    onClick = { onSelectPlayerStone(Stone.WHITE) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(
                    if (state.aiEnabled) R.string.setup_stone_hint else R.string.setup_local_hint,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onStartGame,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.setup_start),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(24.dp))
        }

        FloatingTopBar(
            items = listOf(
                FloatingActionItem(
                    id = "settings",
                    contentDescription = stringResource(R.string.settings_title),
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings,
                ),
            ),
            modifier = Modifier.align(Alignment.TopEnd),
            style = surfaceFloatingStyle(),
        )

        state.error?.let { error ->
            ErrorBanner(
                message = error.toHomeUiText().asString(context),
                onDismiss = onDismissError,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        }
    }
}

/** 主界面单选项：圆角、底色与描边都沿用设置页卡片的样式。 */
@Composable
private fun SetupOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = SetupCardBorderWidth,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SelectedMark(selected = selected)
        }
    }
}

/** 执黑/执白选项；本地双人时两色都由玩家控制，置灰不可选。 */
@Composable
private fun StoneOption(
    stone: Stone,
    title: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.large
    val border = BorderStroke(
        width = SetupCardBorderWidth,
        color = if (selected && enabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
    )
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(
                        color = (if (stone == Stone.BLACK) BlackStone else WhiteStone)
                            .copy(alpha = if (enabled) 1f else 0.4f),
                        shape = CircleShape,
                    ),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.padding(start = 10.dp),
            )
            Spacer(Modifier.weight(1f))
            if (enabled) {
                SelectedMark(selected = selected)
            }
        }
    }

    if (enabled) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border,
            modifier = modifier,
        ) {
            content()
        }
    } else {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border,
            modifier = modifier,
        ) {
            content()
        }
    }
}

/** 选中标记：与设置页一样是主色圆底 + 白色对勾；未选中时占同宽避免跳动。 */
@Composable
private fun SelectedMark(selected: Boolean) {
    if (selected) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.settings_selected),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    } else {
        Box(Modifier.width(24.dp))
    }
}

/** 状态条高度预留：棋盘与其下方状态条一起居中，避免正方形棋盘把状态条挤到屏幕外。 */
private val StatusPanelReserve = 128.dp

/** 主界面卡片描边，与设置页卡片保持一致。 */
private val SetupCardBorderWidth = 1.dp

private const val BOARD_TAG = "gomoku_board"

// 棋盘配色：木色底、黑线、红最后一手
private val BoardColor = Color(0xFFF4D03F)
private val LineColor = Color(0xFF000000)
private val LastStepColor = Color(0xFFE74C3C)
private val WinlineColor = Color(0xFF2E86C1)
private val BlackStone = Color(0xFF000000)
private val WhiteStone = Color(0xFFFFFFFF)
private val StoneBorder = Color(0xFF000000)

/** 棋盘：木色底、坐标、星位、黑白子、手数、最后一手与胜利连线。 */
@Composable
private fun GameBoard(
    state: HomeUiState,
    onPlaceStone: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lastIndex = state.lastMove?.index
    val winning = state.winningLine.toSet()
    // 每帧都会为坐标与最多 225 个手数取字形，缓存太小会抖动，导致点按后画面迟迟不更新
    val measurer = rememberTextMeasurer(cacheSize = 1024)

    Canvas(
        modifier = modifier
            .testTag(BOARD_TAG)
            .semantics { contentDescription = "五子棋棋盘" }
            .pointerInput(state.isFinished) {
                detectTapGestures { offset ->
                    val geometry = boardGeometry(size.width.toFloat(), size.height.toFloat())
                    geometry.indexAt(offset)?.let(onPlaceStone)
                }
            },
    ) {
        val geometry = boardGeometry(size.width, size.height)
        val origin = geometry.origin
        val cell = geometry.cell
        val span = cell * (BOARD_SIZE - 1)
        // 木框铺满整块棋盘区域：右边不再浪费留白，格子和棋子都能再大一圈
        val edge = cell
        val boardLeft = origin.x - edge
        val boardTop = origin.y - edge
        val boardSize = span + edge * 2

        drawRoundRect(
            color = Color.Black.copy(alpha = 0.12f),
            topLeft = Offset(boardLeft + 2f, boardTop + 3f),
            size = Size(boardSize, boardSize),
            cornerRadius = CornerRadius(cell * 0.12f),
        )
        drawRoundRect(
            color = BoardColor,
            topLeft = Offset(boardLeft, boardTop),
            size = Size(boardSize, boardSize),
            cornerRadius = CornerRadius(cell * 0.12f),
        )

        val lineWidth = (cell * 0.03f).coerceAtLeast(1f)
        for (i in 0 until BOARD_SIZE) {
            val x = origin.x + i * cell
            val y = origin.y + i * cell
            drawLine(LineColor, Offset(x, origin.y), Offset(x, origin.y + span), lineWidth)
            drawLine(LineColor, Offset(origin.x, y), Offset(origin.x + span, y), lineWidth)
        }
        drawRect(
            color = LineColor,
            topLeft = origin,
            size = Size(span, span),
            style = Stroke(width = lineWidth * 2.5f),
        )

        // 星位：角点间隔取 size/5，正中再放一颗
        val starPad = BOARD_SIZE / 5
        val starCenter = BOARD_SIZE / 2
        val starRadius = cell * 0.1f
        listOf(
            starPad to starPad,
            BOARD_SIZE - 1 - starPad to starPad,
            starPad to BOARD_SIZE - 1 - starPad,
            BOARD_SIZE - 1 - starPad to BOARD_SIZE - 1 - starPad,
            starCenter to starCenter,
        ).forEach { (sx, sy) ->
            drawCircle(
                color = LineColor,
                radius = starRadius,
                center = Offset(origin.x + sx * cell, origin.y + sy * cell),
            )
        }

        // 坐标：左侧 15..1，底部 A..O，与棋盘线相距半格
        val coordStyle = TextStyle(
            fontSize = (cell * 0.5f).toSp(),
            color = LineColor.copy(alpha = 0.75f),
        )
        for (i in 0 until BOARD_SIZE) {
            val letter = ('A' + i).toString()
            val letterLayout = measurer.measure(letter, coordStyle)
            drawText(
                letterLayout,
                topLeft = Offset(
                    origin.x + i * cell - letterLayout.size.width / 2f,
                    origin.y + span + cell * 0.5f - letterLayout.size.height / 2f,
                ),
            )

            val row = (BOARD_SIZE - i).toString()
            val rowLayout = measurer.measure(row, coordStyle)
            drawText(
                rowLayout,
                topLeft = Offset(
                    origin.x - cell * 0.5f - rowLayout.size.width / 2f,
                    origin.y + i * cell - rowLayout.size.height / 2f,
                ),
            )
        }

        // 棋子与手数：最后一手、连线上的手数标红
        state.moves.forEachIndexed { order, move ->
            val cx = origin.x + (move.index % BOARD_SIZE) * cell
            val cy = origin.y + (move.index / BOARD_SIZE) * cell
            val radius = cell * 0.49f
            drawCircle(
                color = Color.Black.copy(alpha = 0.18f),
                radius = radius,
                center = Offset(cx, cy + cell * 0.04f),
            )
            drawCircle(
                color = if (move.stone == Stone.BLACK) BlackStone else WhiteStone,
                radius = radius,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = StoneBorder.copy(alpha = 0.65f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = cell * 0.025f),
            )

            val numberColor = when {
                winning.contains(move.index) -> LastStepColor
                move.index == lastIndex -> LastStepColor
                move.stone == Stone.BLACK -> Color.White
                else -> Color.Black
            }
            val numberLayout = measurer.measure(
                (order + 1).toString(),
                TextStyle(
                    fontSize = (cell * 0.42f).toSp(),
                    fontWeight = FontWeight.Bold,
                    color = numberColor,
                ),
            )
            drawText(
                numberLayout,
                topLeft = Offset(
                    cx - numberLayout.size.width / 2f,
                    cy - numberLayout.size.height / 2f,
                ),
            )
        }

        if (state.winningLine.size >= 2) {
            val first = state.winningLine.first()
            val last = state.winningLine.last()
            drawLine(
                color = WinlineColor.copy(alpha = 0.8f),
                start = Offset(
                    origin.x + (first % BOARD_SIZE) * cell,
                    origin.y + (first / BOARD_SIZE) * cell,
                ),
                end = Offset(
                    origin.x + (last % BOARD_SIZE) * cell,
                    origin.y + (last / BOARD_SIZE) * cell,
                ),
                strokeWidth = cell * 0.12f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private class BoardGeometry(val origin: Offset, val cell: Float) {
    /**
     * 取离点击处最近的交叉点。这里必须四舍五入而不是截断：截断会把右/下半格判给
     * 左/上的交叉点，再按距离一卡就出现“点半天没反应”的死区。
     */
    fun indexAt(offset: Offset): Int? {
        val x = ((offset.x - origin.x) / cell).roundToInt()
        val y = ((offset.y - origin.y) / cell).roundToInt()
        if (x !in 0 until BOARD_SIZE || y !in 0 until BOARD_SIZE) return null
        return y * BOARD_SIZE + x
    }
}

private fun boardGeometry(width: Float, height: Float): BoardGeometry {
    val side = min(width, height)
    // 15 条线共 14 格，左右再各留一格木边，刚好 16 格铺满，格子和棋子都能再大一圈
    val cell = side / (BOARD_SIZE + 1)
    val padding = cell
    return BoardGeometry(
        origin = Offset((width - side) / 2 + padding, (height - side) / 2 + padding),
        cell = cell,
    )
}

/** 状态条：当前轮到谁 / 谁获胜，外加悔棋与重开。 */
@Composable
private fun GameStatusPanel(
    state: HomeUiState,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val winner = state.winner
    val stone = winner ?: state.nextStone
    val status = when {
        state.aiThinking -> stringResource(R.string.board_ai_thinking)
        winner == Stone.BLACK -> stringResource(R.string.board_win_black)
        winner == Stone.WHITE -> stringResource(R.string.board_win_white)
        state.nextStone == Stone.BLACK -> stringResource(R.string.board_turn_black)
        else -> stringResource(R.string.board_turn_white)
    }
    val modeLabel = if (state.aiEnabled) {
        stringResource(R.string.board_mode_ai, stringResource(state.aiLevel.titleRes()))
    } else {
        stringResource(R.string.board_mode_human)
    }
    val sideLabel = if (state.aiEnabled) {
        stringResource(
            if (state.playerStone == Stone.BLACK) R.string.board_you_black else R.string.board_you_white,
        )
    } else {
        null
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(
                            color = if (stone == Stone.BLACK) BlackStone else WhiteStone,
                            shape = CircleShape,
                        ),
                )
                Column(Modifier.weight(1f)) {
                    Text(text = status, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.board_move_count, state.moves.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onUndo,
                    enabled = state.moves.isNotEmpty() && !state.aiThinking,
                ) {
                    Text(stringResource(R.string.board_undo))
                }
                TextButton(
                    onClick = onRestart,
                    enabled = state.moves.isNotEmpty() && !state.aiThinking,
                ) {
                    Text(stringResource(R.string.board_restart))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 12.dp),
                )
                sideLabel?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.aiThinking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }
        }
    }
}

/** 难度档的展示名；黑先白后，执白时引擎先落子。 */
private fun AiLevel.titleRes(): Int = when (this) {
    AiLevel.EASY -> R.string.board_level_easy
    AiLevel.NORMAL -> R.string.board_level_normal
    AiLevel.HARD -> R.string.board_level_hard
    AiLevel.MASTER -> R.string.board_level_master
}

/** 主界面对应难度的一句话说明。 */
private fun AiLevel.descriptionRes(): Int = when (this) {
    AiLevel.EASY -> R.string.setup_level_easy_desc
    AiLevel.NORMAL -> R.string.setup_level_normal_desc
    AiLevel.HARD -> R.string.setup_level_hard_desc
    AiLevel.MASTER -> R.string.setup_level_master_desc
}

@Composable
private fun RecoveryBanner(onRecover: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "动作队列需要恢复，请先处理已排队动作",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRecover) { Text("恢复动作队列") }
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 8.dp,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            TextButton(onClick = onDismiss) { Text("知道了") }
        }
    }
}

@Preview
@Composable
private fun HomeContentPreview() {
    JasmineTheme {
        HomeScreenContent(
            state = HomeUiState(
                stage = HomeStage.SETUP,
                moves = listOf(
                    BoardMove(index = 7 * BOARD_SIZE + 7, stone = Stone.BLACK),
                    BoardMove(index = 8 * BOARD_SIZE + 8, stone = Stone.WHITE),
                ),
            ),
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
