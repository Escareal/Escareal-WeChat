package com.github.wekite.loader.target

/** Fixed operations only, executed by the module package, never by the WeChat process. */
object InstanceControl {
    const val ACTION = "dev.escareal.wechat.INSTANCE_ACTION"
    const val USER = "instance_user"
    const val ENABLED = "instance_enabled"
    const val RESULT = "instance_result"
    data class Instance(val userId: Int, val enabled: Boolean, val loaded: Boolean, val installedConfirmed: Boolean)
    fun parse(lines: List<String>): List<Instance> = lines.mapNotNull { line ->
        val fields = line.split('\t')
        val user = fields.firstOrNull()?.toIntOrNull() ?: return@mapNotNull null
        if (user !in 0..21474 || fields.size != 4 || fields[1] !in listOf("0", "1") ||
            fields.drop(2).any { it != "0" && it != "1" }) return@mapNotNull null
        Instance(user, fields[2] == "1", fields[3] == "1", fields[1] == "1")
    }.distinctBy { it.userId }.sortedBy { it.userId }

    fun script(user: Int? = null, enabled: Boolean = true): String {
        require(user == null || user in 0..21474)
        val mutation = if (user == null) "" else """
            u=$user
            base=/data/user/§u/com.tencent.mm
            if [ "$user" = 0 ] && [ -L /data/user/0 ]; then base=/data/data/com.tencent.mm; fi
            [ -d "§base/files" ] || exit 65
            [ "§(readlink -f "§base")" = "§base" ] || exit 65
            d=§base/files/escareal_wechat
            [ ! -L "§base/files" ] && [ ! -L "§d" ] || exit 65
            [ ! -L "§d/instance-disabled" ] || exit 65
            owner=§(stat -c %u "§base/files")
            case "§owner" in ''|*[!0-9]*) exit 65;; esac
            [ "§owner" -ge 10000 ] && [ "§((owner / 100000))" = "$user" ] || exit 65
            # Writes drop to the host's UID first. Host-controlled symlinks must never direct a root write.
            su "§owner" -c 'test "§(id -u)" = '"§owner"' || exit 65; d=/data/user/$user/com.tencent.mm/files/escareal_wechat; umask 077; mkdir -p "§d" || exit 65; ${if (enabled) "rm -f \"§d/instance-disabled\"" else ": > \"§d/instance-disabled\""}' || exit 65
            if [ -f /data/adb/modules/escareal_wechat/config.sh ]; then
                sh /data/adb/modules/escareal_wechat/config.sh refresh >/dev/null 2>&1 || exit 66
                sh /data/adb/modules/escareal_wechat/config.sh set $user com.tencent.mm ${if (enabled) 1 else 0} >/dev/null 2>&1 || exit 66
            fi
        """.trimIndent()
        return """
            [ "§(id -u)" = 0 ] || exit 77
            $mutation
            users=§(cmd user list 2>/dev/null | sed -n 's/.*UserInfo{\([0-9][0-9]*\):.*/\1/p')
            for x in /data/user/*/com.tencent.mm /data/user_de/*/com.tencent.mm; do
                [ -d "§x" ] || continue
                y=§{x%/com.tencent.mm}; u=§{y##*/}
                case "§u" in ''|*[!0-9]*) continue;; esac
                users="§users
            §u"
            done
            for u in §(printf '%s\n' "§users" | sed '/^§/d' | sort -nu); do
                case "§u" in ''|*[!0-9]*) continue;; esac
                [ "§u" -le 21474 ] || continue
                installed=1
                if ! cmd package list packages --user "§u" com.tencent.mm 2>/dev/null | grep -qx 'package:com.tencent.mm'; then
                    pm list packages --user "§u" com.tencent.mm 2>/dev/null | grep -qx 'package:com.tencent.mm' || installed=0
                fi
                d=/data/user/§u/com.tencent.mm/files/escareal_wechat
                enabled=1; [ -f "§d/instance-disabled" ] && enabled=0
                loaded=0
                if [ -f "§d/instance-runtime" ] && [ ! -L "§d/instance-runtime" ]; then
                    read uid pid tick rest < "§d/instance-runtime"
                    case "§uid:§pid:§tick" in ''|*[!0-9:]*) pid=0;; esac
                    if [ "§pid" -gt 0 ] 2>/dev/null && [ -r /proc/§pid/status ]; then
                        actual=§(awk '/^Uid:/{print §2}' /proc/§pid/status)
                        start=§(sed 's/.*) //' /proc/§pid/stat | awk '{print §20}')
                        cmd=§(tr '\000' '\n' < /proc/§pid/cmdline | head -n 1)
                        if [ "§actual" = "§uid" ] && [ "§((uid / 100000))" = "§u" ] &&
                            [ "§start" = "§tick" ] && [ "§cmd" = com.tencent.mm ]; then loaded=1; fi
                    fi
                fi
                printf '%s\t%s\t%s\t%s\n' "§u" "§installed" "§enabled" "§loaded"
            done
        """.trimIndent().replace('§', '$')
    }
}
