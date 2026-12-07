package com.duang777.phantomloc.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

private val storeJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * 一个 JSON 文件对应一个 StateFlow。启动时同步读（文件很小），
 * 读不出来就用默认值；每次 [update] 之后异步原子写回。
 */
class JsonStore<T : Any>(
    private val file: File,
    private val serializer: KSerializer<T>,
    default: T,
    private val scope: CoroutineScope,
) {
    private val _flow = MutableStateFlow(load() ?: default)
    val flow: StateFlow<T> = _flow.asStateFlow()
    val value: T get() = _flow.value

    private val writeLock = Mutex()

    fun update(transform: (T) -> T) {
        _flow.update(transform)
        scope.launch {
            writeLock.withLock { persist(_flow.value) }
        }
    }

    private fun load(): T? = try {
        if (file.exists()) storeJson.decodeFromString(serializer, file.readText()) else null
    } catch (_: Exception) {
        null
    }

    private fun persist(value: T) {
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(storeJson.encodeToString(serializer, value))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
            // 磁盘写失败不应该让界面崩掉；内存里的状态仍然有效。
        }
    }
}
