# shellcheck disable=SC2034
SKIPUNZIP=1

# Ask root managers that implement the hot-install protocol to activate this
# update immediately. Managers that do not recognize it ignore the request.
export MODULE_HOT_INSTALL_REQUEST=true

DEBUG=@DEBUG@
SONAME=@SONAME@
SUPPORTED_ABIS="@SUPPORTED_ABIS@"

if [ "$BOOTMODE" ] && [ "$APATCH" ]; then
  ui_print "- Installing from APatch"
  ui_print "- APatch version: ${APATCH_VER:-unknown} (${APATCH_VER_CODE:-unknown})"
elif [ "$BOOTMODE" ] && [ "$SUKISU" ]; then
  ui_print "- Installing from SukiSU"
  ui_print "- SukiSU version: ${KSU_KERNEL_VER_CODE:-unknown} (kernel) + ${KSU_VER_CODE:-unknown} (ksud)"
elif [ "$BOOTMODE" ] && [ "$KSU_NEXT" ]; then
  ui_print "- Installing from KernelSU Next"
  ui_print "- KernelSU Next version: ${KSU_KERNEL_VER_CODE:-unknown} (kernel) + ${KSU_VER_CODE:-unknown} (ksud)"
elif [ "$BOOTMODE" ] && [ "$KSU" ]; then
  ui_print "- Installing from KernelSU / KernelSU Next / SukiSU"
  ui_print "- KernelSU version: ${KSU_KERNEL_VER_CODE:-unknown} (kernel) + ${KSU_VER_CODE:-unknown} (ksud)"
elif [ "$BOOTMODE" ] && [ "$MAGISK_VER_CODE" ]; then
  ui_print "- Installing from Magisk (${MAGISK_VER:-unknown})"
elif [ "$BOOTMODE" ] && [ "$MMRL" ]; then
  ui_print "- Installing from MMRL (${MMRL_VER:-unknown})"
else
  ui_print "*********************************************************"
  ui_print "! Install from recovery is not supported"
  ui_print "! Please install from Magisk, KernelSU, KernelSU Next, SukiSU, APatch or MMRL"
  abort    "*********************************************************"
fi

if [ -n "$API" ] && [ "$API" -lt 28 ]; then
  abort "! Android 9 (API 28) or higher is required (current API: $API)"
fi

case "$MODPATH" in
  /data/adb/modules/escareal_wechat|/data/adb/modules_update/escareal_wechat) ;;
  *) abort "! Unexpected Escareal WeChat installation directory" ;;
esac
[ ! -L "$MODPATH" ] || abort "! Installation directory must not be a symbolic link"

VERSION=$(grep_prop version "${TMPDIR}/module.prop")
VERSION_CODE=$(grep_prop versionCode "${TMPDIR}/module.prop")
PREV_VERSION=$(grep_prop version "/data/adb/modules/escareal_wechat/module.prop" 2>/dev/null)
PREV_VERSION_CODE=$(grep_prop versionCode "/data/adb/modules/escareal_wechat/module.prop" 2>/dev/null)
if [ -n "$PREV_VERSION_CODE" ] && [ -n "$VERSION_CODE" ]; then
  if [ "$VERSION_CODE" -gt "$PREV_VERSION_CODE" ]; then
    ui_print "- Upgrading Escareal WeChat: ${PREV_VERSION:-$PREV_VERSION_CODE} -> $VERSION"
  elif [ "$VERSION_CODE" -lt "$PREV_VERSION_CODE" ]; then
    ui_print "- Rolling back Escareal WeChat: ${PREV_VERSION:-$PREV_VERSION_CODE} -> $VERSION"
  else
    ui_print "- Reinstalling Escareal WeChat $VERSION"
  fi
else
  ui_print "- Installing Escareal WeChat $VERSION"
fi

# Check architecture (native arm64/arm, or ARM-translated Android emulator with arm64-v8a/armeabi-v7a abilist)
EFFECTIVE_ARCH="$ARCH"
support=false
for abi in $SUPPORTED_ABIS; do
  if [ "$EFFECTIVE_ARCH" = "$abi" ]; then
    support=true
  fi
done
if [ "$support" = "false" ]; then
  ABILIST="$(getprop ro.product.cpu.abilist) $(getprop ro.system.product.cpu.abilist)"
  case " $ABILIST " in
    *arm64-v8a*)
      EFFECTIVE_ARCH="arm64"
      support=true
      ui_print "- Detected ARM64 ABI translation on $ARCH host"
      ;;
    *armeabi-v7a*)
      EFFECTIVE_ARCH="arm"
      support=true
      ui_print "- Detected ARM32 ABI translation on $ARCH host"
      ;;
  esac
fi
if [ "$support" = "false" ]; then
  abort "! Unsupported platform: $ARCH (requires arm64-v8a or armeabi-v7a)"
else
  ui_print "- Device platform: $ARCH (target ABI: $EFFECTIVE_ARCH)"
fi

ui_print "- Extracting verify.sh"
unzip -o "$ZIPFILE" 'verify.sh' -d "$TMPDIR" >&2
if [ ! -f "$TMPDIR/verify.sh" ]; then
  ui_print "*********************************************************"
  ui_print "! Unable to extract verify.sh!"
  ui_print "! This zip may be corrupted, please try downloading again"
  abort    "*********************************************************"
fi
. "$TMPDIR/verify.sh"
extract "$ZIPFILE" 'customize.sh'  "$TMPDIR/.vunzip"
extract "$ZIPFILE" 'verify.sh'     "$TMPDIR/.vunzip"
extract "$ZIPFILE" 'sepolicy.rule' "$TMPDIR"

ui_print "- Extracting module files"
extract "$ZIPFILE" 'module.prop'     "$MODPATH"
extract "$ZIPFILE" 'post-fs-data.sh' "$MODPATH"
extract "$ZIPFILE" 'service.sh'      "$MODPATH"
extract "$ZIPFILE" 'config.sh'       "$MODPATH"
extract "$ZIPFILE" 'action.sh'       "$MODPATH"
extract "$ZIPFILE" 'uninstall.sh'    "$MODPATH"
extract "$ZIPFILE" 'webroot/index.html'       "$MODPATH"
extract "$ZIPFILE" 'webroot/css/app.css'      "$MODPATH"
extract "$ZIPFILE" 'webroot/js/bridge.js'     "$MODPATH"
extract "$ZIPFILE" 'webroot/js/app.js'        "$MODPATH"
mv "$TMPDIR/sepolicy.rule" "$MODPATH"

HAS32BIT=false
if [ -n "$(getprop ro.product.cpu.abilist32)" ] || [ -n "$(getprop ro.system.product.cpu.abilist32)" ]; then
  HAS32BIT=true
fi

mkdir -p "$MODPATH/zygisk"

if [ "$EFFECTIVE_ARCH" = "arm64" ]; then
  if [ "$HAS32BIT" = true ]; then
    extract "$ZIPFILE" "lib/armeabi-v7a/lib$SONAME.so" "$MODPATH/zygisk" true
    mv "$MODPATH/zygisk/lib$SONAME.so" "$MODPATH/zygisk/armeabi-v7a.so"
  fi

  ui_print "- Extracting arm64 libraries"
  extract "$ZIPFILE" "lib/arm64-v8a/lib$SONAME.so" "$MODPATH/zygisk" true
  mv "$MODPATH/zygisk/lib$SONAME.so" "$MODPATH/zygisk/arm64-v8a.so"
elif [ "$EFFECTIVE_ARCH" = "arm" ]; then
  ui_print "- Extracting arm libraries"
  extract "$ZIPFILE" "lib/armeabi-v7a/lib$SONAME.so" "$MODPATH/zygisk" true
  mv "$MODPATH/zygisk/lib$SONAME.so" "$MODPATH/zygisk/armeabi-v7a.so"
else
  abort "! Unsupported platform: $ARCH"
fi

# Extract each APK, then derive the DEX payload required by the
# InMemoryDexClassLoader bootstrap. Keeping DEX only inside the APK avoids
# storing the same bytes twice in the module ZIP.
extract_payload_dex() {
  payload_apk=$1
  installed_payload_dir=$2

  # A hot update may replace an APK with fewer DEX files. Remove all derived
  # files first so a stale classesN.dex cannot remain loadable.
  rm -f "$installed_payload_dir"/classes*.dex "$installed_payload_dir/dex.list"
  unzip -o "$payload_apk" 'classes*.dex' -d "$installed_payload_dir" >&2 ||
    abort "! Unable to extract DEX payload from $payload_apk"

  dex_max=0
  for dex_path in "$installed_payload_dir"/classes*.dex; do
    [ -f "$dex_path" ] || continue
    dex_name=${dex_path##*/}
    case "$dex_name" in
      classes.dex)
        dex_number=1
        ;;
      classes[0-9]*.dex)
        dex_number=${dex_name#classes}
        dex_number=${dex_number%.dex}
        case "$dex_number" in
          ''|*[!0-9]*|0*|1) abort "! Invalid DEX payload entry: $dex_name" ;;
        esac
        ;;
      *)
        abort "! Invalid DEX payload entry: $dex_name"
        ;;
    esac
    if [ "$dex_number" -gt "$dex_max" ]; then
      dex_max=$dex_number
    fi
  done

  [ "$dex_max" -ge 1 ] || abort "! APK does not contain classes.dex: $payload_apk"
  : > "$installed_payload_dir/dex.list" ||
    abort "! Unable to create DEX list for $payload_apk"
  dex_number=1
  while [ "$dex_number" -le "$dex_max" ]; do
    if [ "$dex_number" -eq 1 ]; then
      dex_name=classes.dex
    else
      dex_name="classes$dex_number.dex"
    fi
    [ -f "$installed_payload_dir/$dex_name" ] ||
      abort "! APK has a non-contiguous classes*.dex sequence: $payload_apk"
    printf '%s\n' "$dex_name" >> "$installed_payload_dir/dex.list" ||
      abort "! Unable to write DEX list for $payload_apk"
    dex_number=$((dex_number + 1))
  done
}

ui_print "- Extracting Escareal WeChat payload"
mkdir -p "$MODPATH/payload"
extract "$ZIPFILE" "payload/wekite.apk" "$MODPATH"
extract_payload_dex "$MODPATH/payload/wekite.apk" "$MODPATH/payload"
ui_print "  Payload installed to $MODPATH/payload"

ui_print "- Setting permissions"
set_perm_recursive "$MODPATH/zygisk" 0 0 0755 0644
set_perm_recursive "$MODPATH/payload" 0 0 0755 0644
set_perm "$MODPATH/module.prop" 0 0 0644
set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/config.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755

# Best-effort sync of the companion app (supports upgrade & rollback with -r -d).
if command -v pm >/dev/null 2>&1 && [ "$(getprop sys.boot_completed)" = "1" ]; then
  ui_print "- Syncing companion app (dev.escareal.wechat)"
  if pm install -r -d "$MODPATH/payload/wekite.apk" >/dev/null 2>&1; then
    ui_print "  Companion app synced successfully"
  else
    ui_print "  ! Companion app auto-sync skipped (install standalone APK manually if needed)"
  fi
fi

# Preserve existing injection-targets.tsv across upgrades/rollbacks.
if [ -f /data/adb/escareal_wechat/injection-targets.tsv ]; then
  ui_print "- Preserved existing injection target configuration"
fi

# KernelSU assigns the WebUI directory's mode and SELinux context itself.
# Do not include $MODPATH/webroot in a recursive set_perm call.
