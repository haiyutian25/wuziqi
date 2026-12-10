package com.jasmine.domain.usecase

import com.jasmine.core.common.AppResult
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.EngineMove
import com.jasmine.domain.model.EngineStone
import com.jasmine.domain.repository.GomokuEngine
import javax.inject.Inject

/** 请求引擎在给定局面下落一手；线程与超时由引擎实现负责。 */
class RequestAiMoveUseCase @Inject constructor(
    private val engine: GomokuEngine,
) {
    suspend operator fun invoke(stones: List<EngineStone>, level: AiLevel): AppResult<EngineMove> =
        engine.bestMove(stones, level)
}
