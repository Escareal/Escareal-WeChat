#!/system/bin/sh

# This private module directory contains only Escareal state and backups.
rm -rf -- /data/adb/escareal_wechat || exit 1

# Work relative to the physical directory and reject symlink redirects
# anywhere above it. The entries passed here are fixed module-owned names.
remove_entries() (
  directory=$1
  shift
  [ -d "$directory" ] || exit 0
  CDPATH= cd -P "$directory" || exit 1
  [ "$(pwd -P)" = "$directory" ] || exit 1
  rm -rf -- "$@"
)

failed=0
for user_root in /data/user/[0-9]* /data/user_de/[0-9]*; do
  user_id=${user_root##*/}
  case "$user_id" in ''|*[!0-9]*) continue ;; esac
  package_root=$user_root/com.tencent.mm
  # Android commonly aliases /data/user/0 to /data/data.
  if [ "$user_root" = /data/user/0 ] && [ -L "$user_root" ]; then
    package_root=/data/data/com.tencent.mm
  fi
  remove_entries "$package_root/files" escareal_wechat wekite_skip_rewarded_js || failed=1
  remove_entries "$package_root/cache" escareal_wechat escareal-voice-playback || failed=1
  remove_entries "$package_root/shared_prefs" \
    escareal_group_keyword_history.xml escareal_group_keyword_history.xml.bak \
    escareal_voice_playback.xml escareal_voice_playback.xml.bak || failed=1
done

for media_user in /data/media/[0-9]*; do
  user_id=${media_user##*/}
  case "$user_id" in ''|*[!0-9]*) continue ;; esac
  package_root=$media_user/Android/data/com.tencent.mm
  remove_entries "$package_root/files" escareal_wechat || failed=1
  remove_entries "$package_root/cache" escareal_wechat || failed=1
done

# Keep public exports and every unrelated app or module directory.
exit "$failed"
