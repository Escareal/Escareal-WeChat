package com.github.wekite.loader.target

import android.os.Process
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.WeLogger
import java.io.File

/** Owned by the current host's Android sandbox, never shared between users. */
object InstanceRuntime {
    private fun directory() = File(HostInfo.application.filesDir, "escareal_wechat")
    fun enabled(): Boolean = !File(directory(), "instance-disabled").exists()
    fun setEnabled(enabled: Boolean) {
        val dir = directory()
        check(dir.isDirectory || dir.mkdirs())
        val marker = File(dir, "instance-disabled")
        if (enabled) check(!marker.exists() || marker.delete())
        else marker.writeText("disabled\n")
    }
    fun recordMenuReady() {
        if (Process.myUid() < 10000) return
        runCatching {
            val dir = directory()
            check(dir.isDirectory || dir.mkdirs())
            val start = File("/proc/self/stat").readText().substringAfterLast(") ")
                .split(' ')[19].toLong()
            val target = File(dir, "instance-runtime")
            val temp = File(dir, "instance-runtime.tmp-${Process.myPid()}")
            temp.writeText("${Process.myUid()} ${Process.myPid()} $start\n")
            check(temp.renameTo(target))
        }.onFailure {
            WeLogger.w("InstanceRuntime", "Failed to record menu ready marker: ${it.javaClass.simpleName}")
        }
    }
}
