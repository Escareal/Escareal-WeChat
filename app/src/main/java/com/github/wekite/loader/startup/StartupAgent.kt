package com.github.wekite.loader.startup

import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import dev.ujhhgtg.reflekt.utils.ReflectionClassLoader
import com.github.wekite.R
import com.github.wekite.loader.abc.IHookBridge
import com.github.wekite.loader.abc.ILoaderService
import com.github.wekite.loader.entry.zygisk.ArtHookBridge
import com.github.wekite.loader.entry.zygisk.ZygiskLoaderService
import com.github.wekite.loader.utils.HybridClassLoader
import com.github.wekite.loader.utils.NativeLoader
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.WeLogger
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.io.File
import java.lang.reflect.Field
import java.security.MessageDigest

object StartupAgent {

    private const val TAG = "StartupAgent"
    private const val WECHAT_8080_VERSION_CODE = 3220L
    private const val WECHAT_8080_SIGNER =
        "0fe4ff85c215918396dadc7cd8ce6963339af33d37751a56e54c7206b63a3c7c"

    private val startupLock = Any()

    @Volatile
    private var initialized = false

    fun startup(
        loaderService: ILoaderService,
        hookBridge: IHookBridge?,
        modulePath: String,
        application: Application
    ) = synchronized(startupLock) {
        if (initialized) {
            return@synchronized
        }

        if (loaderService is ZygiskLoaderService) {
            val expected = WECHAT_8080_VERSION_CODE
            val observed = runCatching {
                application.packageManager.getPackageInfo(application.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            }.getOrNull()
            val signer = observed?.signingInfo?.apkContentsSigners?.singleOrNull()?.let {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
            }
            val expectedSigner = WECHAT_8080_SIGNER.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            if (Build.VERSION.SDK_INT != 37 || !android.os.Process.is64Bit() ||
                expected <= 0 || observed?.longVersionCode != expected ||
                observed?.versionName != "8.0.80" || signer == null ||
                !MessageDigest.isEqual(signer, expectedSigner)
            ) {
                WeLogger.w(TAG, "微信版本未经确认，跳过模块启动")
                return@synchronized
            }
        }

        val realClassLoader = application.baseContext.classLoader
        HybridClassLoader.hostClassLoader = realClassLoader
        ReflectionClassLoader.value = realClassLoader

        if (R.string.res_inject_success ushr 24 == 0x7f) {
            throw AssertionError("module resource package ID must not be 0x7f")
        }

        StartupInfo.modulePath = modulePath
        StartupInfo.loaderService = loaderService
        StartupInfo.hookBridge = hookBridge

        ensureHiddenApiAccess()
        if (loaderService !is ZygiskLoaderService) {
            checkWxForModulePath(modulePath)
        }

        HostInfo.init(application)
        if (com.github.wekite.utils.TargetProcesses.isInMain) {
            com.github.wekite.loader.target.InstanceRuntime.recordProcessInjected(
                loaderName = loaderService.entryPointName,
                menuReady = false,
            )
        }
        NativeLoader.init(application)
        if (hookBridge is ArtHookBridge) {
            hideModuleLibraries(hookBridge)
        }
        WeLauncher.init(application)

        // Only commit after every required startup phase completes. The caller
        // already logs a thrown failure, and a later lifecycle callback can retry.
        initialized = true
    }

    private fun hideModuleLibraries(hookBridge: ArtHookBridge) {
        runCatching { hookBridge.hideLoadedModuleLibraries() }
            .onSuccess { hidden ->
                WeLogger.i(
                    TAG,
                    "hid loaded module libraries"
                )
                if (!hidden) WeLogger.w(TAG, "module native-library hiding was incomplete")
            }
            .onFailure {
                WeLogger.e(TAG, "failed to hide module libraries", it)
            }
    }

    private fun checkWxForModulePath(modulePath: String) {
        val moduleFile = File(modulePath)
        if (moduleFile.canWrite()) {
            WeLogger.w(TAG, "module path is writable: $modulePath\nthis may cause issues on Android 15+, please check your Xposed framework")
        }
    }

    private fun ensureHiddenApiAccess() {
        if (!isHiddenApiAccessible()) {
            WeLogger.w(
                TAG,
                "hidden api is not accessible, SDK_INT is ${Build.VERSION.SDK_INT}"
            )
            HiddenApiBypass.setHiddenApiExemptions("L")
        }
    }

    @SuppressLint("BlockedPrivateApi", "PrivateApi")
    fun isHiddenApiAccessible(): Boolean {
        val kContextImpl = runCatching {
            Class.forName("android.app.ContextImpl")
        }.getOrElse { return false }

        var mActivityToken: Field? = null
        var mToken: Field? = null

        try {
            mActivityToken = kContextImpl.getDeclaredField("mActivityToken")
        } catch (_: NoSuchFieldException) {
        }
        try {
            mToken = kContextImpl.getDeclaredField("mToken")
        } catch (_: NoSuchFieldException) {
        }

        return mActivityToken != null || mToken != null
    }
}
