package com.jasmine.data.engine

import com.jasmine.domain.model.EngineMove
import com.jasmine.domain.model.EngineStone

/** Rapfi 文本协议的拼装与解析，保持纯函数，方便单测。 */
internal object RapfiProtocol {
    private val MOVE_LINE = Regex("""^\s*(-?\d+)\s*,\s*(-?\d+)\s*$""")
    private val WINRATE_LINE = Regex("""INFO WINRATE\s+([0-9.]+)""")

    /** BOARD x,y,side ... DONE；side 1=黑 2=白。 */
    fun boardCommand(stones: List<EngineStone>): String = buildString {
        append("BOARD")
        stones.forEach { stone ->
            append(' ')
            append(stone.x)
            append(',')
            append(stone.y)
            append(',')
            append(if (stone.black) 1 else 2)
        }
        append(" DONE")
    }

    /** 取最后一条 `x,y` 落子行；( -1,-1 ) 视为没有可走的点。 */
    fun parseBestMove(output: String): EngineMove? {
        val line = output.lineSequence()
            .mapNotNull { MOVE_LINE.matchEntire(it)?.groupValues }
            .lastOrNull()
            ?: return null
        val x = line[1].toIntOrNull() ?: return null
        val y = line[2].toIntOrNull() ?: return null
        if (x < 0 || y < 0) return null
        return EngineMove(x = x, y = y, winRate = parseWinRate(output))
    }

    fun parseWinRate(output: String): Double? =
        WINRATE_LINE.findAll(output).lastOrNull()?.groupValues?.get(1)?.toDoubleOrNull()

    /** 从输出里找最后一条 ERROR，用于把引擎内部错误带回上层。 */
    fun parseError(output: String): String? =
        output.lineSequence().lastOrNull { it.startsWith("ERROR", ignoreCase = true) }
}
