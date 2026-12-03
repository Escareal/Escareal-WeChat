package com.github.wekite.loader.target

import android.os.Process
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.WeLogger
import java.io.File

/**
 * Per-Android-user runtime state owned by the current host's sandbox.
 * Never shared between Main WeChat (User 0) and Clone WeChat (e.g. ColorOS User 999).
 */
object InstanceRuntime {
    @Volatile
    private var lastLoaderName: String = "unknown"

    @Volatile
    private var injectedInCurrentProcess: Boolean = false

    @Volatile
    private var menuReadyInCurrentProcess: Boolean = false

    fun currentUserId(): Int = Process.myUid() / 100000

    fun currentLoaderName(): String = lastLoaderName

    fun isCurrentProcessInjected(): Boolean = injectedInCurrentProcess

    fun isCurrentMenuReady(): Boolean = menuReadyInCurrentProcess

    private fun directory() = File(HostInfo.application.filesDir, "escareal_wechat")

    fun enabled(): Boolean = !File(directory(), "instance-disabled").exists()

    fun setEnabled(enabled: Boolean) {
        val dir = directory()
        check(dir.isDirectory || dir.mkdirs())
        val marker = File(dir, "instance-disabled")
        if (enabled) check(!marker.exists() || marker.delete())
        else marker.writeText("disabled\n")
    }

    private fun sanitizeLoader(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "unknown" }.take(32)

    /**
     * Records verified module injection for the current host process & Android User ID.
     * Format: `<uid> <pid> <startTick> <menuReady:0|1> <loader>`
     */
    fun recordProcessInjected(loaderName: String = lastLoaderName, menuReady: Boolean = menuReadyInCurrentProcess) {
        if (Process.myUid() < 10000) return
        val cleanLoader = sanitizeLoader(loaderName)
        lastLoaderName = cleanLoader
        injectedInCurrentProcess = true
        if (menuReady) menuReadyInCurrentProcess = true
        runCatching {
            val dir = directory()
            check(dir.isDirectory || dir.mkdirs())
            val start = File("/proc/self/stat").readText().substringAfterLast(") ")
                .split(' ')[19].toLong()
            val target = File(dir, "instance-runtime")
            val temp = File(dir, "instance-runtime.tmp-${Process.myPid()}")
            val readyBit = if (menuReadyInCurrentProcess) 1 else 0
            temp.writeText("${Process.myUid()} ${Process.myPid()} $start $readyBit $cleanLoader\n")
            check(temp.renameTo(target))
        }.onFailure {
            WeLogger.w("InstanceRuntime", "Failed to record runtime marker: ${it.javaClass.simpleName}")
        }
    }

    fun recordMenuReady() {
        recordProcessInjected(loaderName = lastLoaderName, menuReady = true)
    }
}
