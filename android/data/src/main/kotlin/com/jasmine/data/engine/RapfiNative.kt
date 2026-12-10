package com.jasmine.data.engine

/** JNI 入口：与 `librapfi.so` 里的 `Java_com_jasmine_data_engine_RapfiNative_*` 一一对应。 */
internal object RapfiNative {
    init {
        System.loadLibrary("rapfi")
    }

    external fun nativeInit(configPath: String): Boolean
    external fun nativeExec(command: String): String
    external fun nativeStop()
    external fun nativeRelease()
    external fun nativeVersion(): String
}
