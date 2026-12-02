package com.github.wekite.activity.settings

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton

/** No invented contact identity and no restored upstream promotion. */
@Composable
internal fun ProjectWelcomeDialog() {
    var visible by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    if (!visible) return
    Dialog(onDismissRequest = { visible = false }) {
        LiquidGlassCard {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Escareal WeChat", fontSize = 23.sp)
                Text("私人自用 · 本地配置 · 液态玻璃", fontSize = 13.sp)
                Text("在功能页独立选择功能，在设置页调整当前微信实例的外观。账号及配置按 Android 用户隔离。")
                Text("项目尚未配置可核实的作者资料与 QQ 群号，暂不提供加群链接。", fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(text = "稍后再说", onClick = { visible = false })
                    TextButton(text = "关闭", onClick = { visible = false })
                }
            }
        }
    }
}
