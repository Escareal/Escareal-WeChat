package com.github.wekite.loader.entry.zygisk

import android.util.Log
import androidx.annotation.Keep
import com.github.wekite.loader.abc.IClassLoaderHelper
import com.github.wekite.loader.abc.ILoaderService

@Keep
internal class ZygiskLoaderService(
    private val modulePath: String,
    private val versionName: String,
    private val versionCode: Int,
) : ILoaderService {

    override var classLoaderHelper: IClassLoaderHelper? = null

    override val loaderName: String = "Zygisk 加载器"

    override val entryPointName: String = "com.github.wekite.loader.entry.zygisk.ZygiskEntry"

    override val loaderVersionName: String get() = versionName

    override val loaderVersionCode: Int get() = versionCode

    override val mainModulePath: String get() = modulePath

    // Loader callbacks may run before HostInfo / WeLogger are initialized.
    // Never print host-supplied text or Throwable.message (may contain personal data).
    @Suppress("UNUSED_PARAMETER")
    override fun log(msg: String) {
        Log.i(TAG, "loader event")
    }

    override fun log(tr: Throwable) {
        val frame = tr.stackTrace.firstOrNull {
            it.className.startsWith("com.github.wekite.")
        }
        val location = frame?.let { "${it.className}.${it.methodName}:${it.lineNumber}" }
            ?: "module loader"
        Log.e(TAG, "loader failure at $location")
    }

    override fun queryExtension(key: String, vararg args: Any?): Any? = null

    companion object {
        private const val TAG = "ZygiskLoaderService"
    }
}
