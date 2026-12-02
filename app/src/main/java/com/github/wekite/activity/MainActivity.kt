package com.github.wekite.activity

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import com.github.wekite.activity.settings.EXTRA_SHOW_UPDATES
import com.github.wekite.activity.settings.SettingsActivity
import com.github.wekite.constants.PackageNames
import com.github.wekite.loader.target.InstanceControl
import com.topjohnwu.superuser.Shell

/** No standalone UI, installer or general root console. */
class MainActivity : ComponentActivity() {
    private val timeout = Handler(Looper.getMainLooper())
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (callingPackage != PackageNames.WECHAT || savedInstanceState != null) { finish(); return }
        if (intent.getBooleanExtra(EXTRA_SHOW_UPDATES, false)) {
            startActivity(Intent(this, SettingsActivity::class.java).putExtra(EXTRA_SHOW_UPDATES, true))
            finish(); return
        }
        val action = intent.getStringExtra(InstanceControl.ACTION)
        if (action != "scan" && action != "set") { finish(); return }
        val user = if (action == "set") intent.getIntExtra(InstanceControl.USER, -1) else null
        if (user != null && user !in 0..21474) { finish(); return }
        timeout.postDelayed({ setResult(RESULT_CANCELED); finish() }, 15_000)
        Shell.cmd(InstanceControl.script(user, intent.getBooleanExtra(InstanceControl.ENABLED, false))).submit { result ->
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    timeout.removeCallbacksAndMessages(null)
                    if (result.isSuccess) setResult(RESULT_OK,
                        Intent().putStringArrayListExtra(InstanceControl.RESULT, ArrayList(result.out)))
                    else setResult(RESULT_CANCELED)
                    finish()
                }
            }
        }
    }
    override fun onDestroy() { timeout.removeCallbacksAndMessages(null); super.onDestroy() }
}
