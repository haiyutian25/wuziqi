package com.jasmine.domain.model

/** 人机对战的难度档位；具体线程/时间/棋力由实现层映射。 */
enum class AiLevel {
    EASY,
    NORMAL,
    HARD,
    MASTER,
}

/** 棋盘上已经落下的一颗棋子，供引擎复盘局面。 */
data class EngineStone(
    val x: Int,
    val y: Int,
    val black: Boolean,
)

/** 引擎给出的落点；x/y 为 0 基坐标，winRate 为引擎视角的胜率（可能为空）。 */
data class EngineMove(
    val x: Int,
    val y: Int,
    val winRate: Double? = null,
)
