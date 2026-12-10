package com.jasmine.domain.repository

import com.jasmine.core.common.AppResult
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.EngineMove
import com.jasmine.domain.model.EngineStone

/**
 * 五子棋引擎端口。实现可以是本地原生引擎，也可以是远端服务；
 * 领域层只关心“给局面和时间档位，拿回一手棋”。
 */
interface GomokuEngine {
    /**
     * 为当前局面计算下一手。
     *
     * @param stones 已落子序列（按手数顺序），黑先。
     * @param level 难度档位。
     */
    suspend fun bestMove(stones: List<EngineStone>, level: AiLevel): AppResult<EngineMove>

    /** 释放引擎资源；再次使用前会重新初始化。 */
    fun close()
}
