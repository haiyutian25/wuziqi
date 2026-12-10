package com.jasmine.domain.fake

import com.jasmine.core.common.AppResult
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.EngineMove
import com.jasmine.domain.model.EngineStone
import com.jasmine.domain.repository.GomokuEngine

/** 测试用引擎：记录请求，返回固定落点。 */
class FakeGomokuEngine(
    var result: AppResult<EngineMove> = AppResult.Success(EngineMove(x = 0, y = 0)),
) : GomokuEngine {
    val requests = mutableListOf<Pair<List<EngineStone>, AiLevel>>()
    var closed = false

    override suspend fun bestMove(
        stones: List<EngineStone>,
        level: AiLevel,
    ): AppResult<EngineMove> {
        requests += stones to level
        return result
    }

    override fun close() {
        closed = true
    }
}
