#!/system/bin/sh

MODDIR=${0%/*}
CONFIG_SCRIPT=$MODDIR/config.sh
export PATH=/system/bin:/system/xbin:/vendor/bin:/product/bin:/apex/com.android.runtime/bin:$PATH

VERSION=$(sed -n 's/^version=//p' "$MODDIR/module.prop" 2>/dev/null | head -n 1)
printf '%s\n' "Escareal WeChat ${VERSION:-unknown}"

if [ -x "$CONFIG_SCRIPT" ]; then
  enabled_count=$("$CONFIG_SCRIPT" list 2>/dev/null | awk -F '\t' '$3 == "1" { c++ } END { print c + 0 }')
  printf '%s\n' "- 已启用注入目标数: ${enabled_count:-0}"
fi

if pm path dev.escareal.wechat >/dev/null 2>&1; then
  printf '%s\n' "- 正在打开 Escareal WeChat 控制中心..."
  if am start -n dev.escareal.wechat/com.github.wekite.activity.EscarealHubActivity >/dev/null 2>&1; then
    exit 0
  fi
fi

printf '%s\n' "- 请通过微信主页右上角 + 菜单或 WebUI 管理模块设置。"
exit 0
