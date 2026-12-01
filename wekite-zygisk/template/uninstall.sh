#!/system/bin/sh

# Keep upgrades persistent, but a real module uninstall must not leave an
# allow-list that silently re-enables injection on a later fresh installation.
STATE_DIR=/data/adb/escareal_wechat
[ ! -L "$STATE_DIR" ] || exit 1
rm -f "$STATE_DIR/injection-targets.tsv" "$STATE_DIR/webui-private.log" "$STATE_DIR/webui-private.log.1"
rm -rf "$STATE_DIR/.injection-targets.lock"
rmdir "$STATE_DIR" 2>/dev/null || true

# Remove only this module's copies. Never recurse into a WeChat root and never
# touch Download/escareal_wechat, which may contain a user-created backup.
remove_module_path() {
  module_path=$1
  case "$module_path" in
    /data/user/*/com.tencent.mm/*|/data/user_de/*/com.tencent.mm/*|/data/media/*/Android/data/com.tencent.mm/*) ;;
    *) return 1 ;;
  esac
  [ -L "$module_path" ] && rm -f -- "$module_path"
  [ -d "$module_path" ] || return 0
  rm -rf -- "$module_path"
}

for user_root in /data/user/[0-9]* /data/user_de/[0-9]*; do
  package_root=$user_root/com.tencent.mm
  [ -d "$package_root" ] || continue
  remove_module_path "$package_root/files/escareal_wechat"
  remove_module_path "$package_root/cache/escareal_wechat"
done

for media_user in /data/media/[0-9]*; do
  package_root=$media_user/Android/data/com.tencent.mm
  [ -d "$package_root" ] || continue
  remove_module_path "$package_root/files/escareal_wechat"
  remove_module_path "$package_root/cache/escareal_wechat"
done
