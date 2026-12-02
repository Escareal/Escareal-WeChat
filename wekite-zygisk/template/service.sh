#!/system/bin/sh

MODDIR=${0%/*}
[ "$MODDIR" = /data/adb/modules/escareal_wechat ] || exit 0
[ ! -L "$MODDIR" ] && [ ! -L "$MODDIR/module.prop" ] || exit 1
grep -qx 'id=escareal_wechat' "$MODDIR/module.prop" || exit 1

# Normal boot waits for Package Manager to finish loading. The companion may
# call this once after denying a new WeChat process on a running device.
if [ "$1" != --check-now ]; then
  attempt=0
  until [ "$(getprop sys.boot_completed)" = 1 ]; do
    [ "$attempt" -lt 120 ] || exit 0
    attempt=$((attempt + 1))
    sleep 2
  done
fi
[ "$(getprop sys.boot_completed)" = 1 ] || exit 0

# A missing/unreadable/invalid snapshot must never authorize deletion.
settings_apk_missing() {
  awk '
    $1 == "com.android.settings" && $2 ~ /^[0-9]+$/ { ready = 1 }
    $1 == "dev.escareal.wechat" { installed = 1 }
    END { if (!ready || installed) exit 1 }
  ' /data/system/packages.list
}
settings_apk_missing || exit 0

# On file-based encryption, wait for the primary user's private data on boot.
# New target processes stay blocked by the companion while cleanup is deferred.
if [ "$(getprop ro.crypto.type)" = file ]; then
  attempt=0
  until [ "$(getprop sys.user.0.ce_available)" = true ]; do
    [ "$1" != --check-now ] && [ "$attempt" -lt 120 ] || exit 0
    attempt=$((attempt + 1))
    sleep 2
  done
  settings_apk_missing || exit 0
fi

# Only the project's active and pending slots are eligible. Disable before
# cleanup so reinstalling the APK alone cannot reactivate a removed module.
for slot in "$MODDIR" /data/adb/modules_update/escareal_wechat; do
  [ ! -L "$slot" ] && [ -d "$slot" ] || continue
  [ ! -L "$slot/module.prop" ] || continue
  grep -qx 'id=escareal_wechat' "$slot/module.prop" || continue
  [ ! -L "$slot/disable" ] && [ ! -L "$slot/remove" ] || continue
  touch "$slot/disable" "$slot/remove" || exit 1
done
[ ! -L "$MODDIR/uninstall.sh" ] || exit 1
/system/bin/sh "$MODDIR/uninstall.sh"
