package com.jasmine.data.engine

import android.content.Context
import com.jasmine.core.common.AppError
import com.jasmine.core.common.AppResult
import com.jasmine.core.common.IoDispatcher
import com.jasmine.core.logger.Logger
import com.jasmine.domain.model.AiLevel
import com.jasmine.domain.model.EngineMove
import com.jasmine.domain.model.EngineStone
import com.jasmine.domain.repository.GomokuEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rapfi 引擎的 Android 实现：首次使用时把配置与权重从 assets 解压到 filesDir，
 * 之后所有协议命令都串行发给原生库，避免并发改同一份引擎状态。
 */
@Singleton
class RapfiEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger,
) : GomokuEngine {
    private val mutex = Mutex()
    private var initialized = false

    override suspend fun bestMove(
        stones: List<EngineStone>,
        level: AiLevel,
    ): AppResult<EngineMove> = withContext(ioDispatcher) {
        mutex.withLock {
            try {
                if (!ensureInitialized()) {
                    return@withLock AppResult.Failure(
                        AppError.Business(code = "ENGINE_INIT", message = "引擎初始化失败"),
                    )
                }

                val preset = level.preset()
                exec("INFO RULE 0")
                exec("INFO THREAD_NUM ${preset.threads}")
                exec("INFO HASH_SIZE ${preset.hashKb}")
                exec("INFO TIMEOUT_TURN ${preset.turnMs}")
                exec("INFO STRENGTH ${preset.strength}")
                exec("INFO SHOW_DETAIL 0")

                val output = exec(RapfiProtocol.boardCommand(stones))
                val move = RapfiProtocol.parseBestMove(output)
                if (move != null) {
                    AppResult.Success(move)
                } else {
                    val detail = RapfiProtocol.parseError(output) ?: output.takeLast(200)
                    logger.error("Rapfi returned no move: $detail")
                    AppResult.Failure(
                        AppError.Business(code = "ENGINE_NO_MOVE", message = detail),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                logger.error("Rapfi search failed", e)
                AppResult.Failure(AppError.Unknown)
            }
        }
    }

    override fun close() {
        if (!initialized)
            return
        try {
            RapfiNative.nativeRelease()
        } finally {
            initialized = false
        }
    }

    /** 通知原生层停止当前搜索；搜索线程会尽快退出。 */
    fun stopThinking() {
        if (initialized) RapfiNative.nativeStop()
    }

    private fun ensureInitialized(): Boolean {
        if (initialized)
            return true
        return try {
            val dir = ensureAssets()
            val ok = RapfiNative.nativeInit(File(dir, CONFIG_NAME).absolutePath)
            if (!ok) {
                logger.error("Rapfi failed to load config from ${dir.absolutePath}")
                return false
            }
            val startOutput = RapfiNative.nativeExec("START $BOARD_SIZE")
            if (startOutput.contains("ERROR", ignoreCase = true)) {
                logger.error("Rapfi rejected START $BOARD_SIZE: $startOutput")
                return false
            }
            initialized = true
            true
        } catch (error: Throwable) {
            logger.error("Rapfi engine init failed", error)
            false
        }
    }

    private fun ensureAssets(): File {
        val dir = File(context.filesDir, "$ASSET_ROOT/$ASSETS_VERSION")
        val marker = File(dir, ".ready")
        if (marker.isFile)
            return dir

        dir.mkdirs()
        ASSET_FILES.forEach { name ->
            context.assets.open("$ASSET_ROOT/$name").use { input ->
                File(dir, name).outputStream().use { output -> input.copyTo(output) }
            }
        }
        marker.writeText("ok")
        return dir
    }

    private fun exec(command: String): String = RapfiNative.nativeExec(command)

    private data class Preset(
        val strength: Int,
        val threads: Int,
        val turnMs: Int,
        val hashKb: Int,
    )

    private fun AiLevel.preset(): Preset = when (this) {
        AiLevel.EASY -> Preset(strength = 20, threads = 1, turnMs = 500, hashKb = 8 * 1024)
        AiLevel.NORMAL -> Preset(strength = 55, threads = 2, turnMs = 1_000, hashKb = 8 * 1024)
        AiLevel.HARD -> Preset(strength = 90, threads = 4, turnMs = 2_000, hashKb = 12 * 1024)
        AiLevel.MASTER -> Preset(strength = 100, threads = 6, turnMs = 4_000, hashKb = 16 * 1024)
    }

    private companion object {
        const val BOARD_SIZE = 15
        const val ASSET_ROOT = "engine"
        const val ASSETS_VERSION = 1
        const val CONFIG_NAME = "config.toml"
        val ASSET_FILES = listOf(CONFIG_NAME, "model210901.bin", "mix9svqfreestyle_bsmix.bin.lz4")
    }
}
