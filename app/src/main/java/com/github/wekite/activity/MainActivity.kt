package com.github.wekite.activity

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import com.github.wekite.constants.PackageNames
import com.github.wekite.loader.target.InstanceControl
import com.topjohnwu.superuser.Shell

/**
 * Dual-purpose module entry:
 * - When called by WeChat with Root IPC extras (`scan`/`set`), runs invisibly and returns the result.
 * - When opened normally, forwards directly into [EscarealHubActivity] (the unified iOS 26 Liquid Glass Hub).
 */
class MainActivity : ComponentActivity() {
    private val timeout = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent?.getStringExtra(InstanceControl.ACTION)
        if (callingPackage == PackageNames.WECHAT && (action == "scan" || action == "set")) {
            if (savedInstanceState != null) {
                finish()
                return
            }
            val user = if (action == "set") intent.getIntExtra(InstanceControl.USER, -1) else null
            if (user != null && user !in 0..21474) {
                finish()
                return
            }
            timeout.postDelayed({ setResult(RESULT_CANCELED); finish() }, 15_000)
            Shell.cmd(InstanceControl.script(user, intent.getBooleanExtra(InstanceControl.ENABLED, false))).submit { result ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        timeout.removeCallbacksAndMessages(null)
                        if (result.isSuccess) {
                            setResult(
                                RESULT_OK,
                                Intent().putStringArrayListExtra(InstanceControl.RESULT, ArrayList(result.out)),
                            )
                        } else {
                            setResult(RESULT_CANCELED)
                        }
                        finish()
                    }
                }
            }
            return
        }

        startActivity(Intent(this, EscarealHubActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        timeout.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
