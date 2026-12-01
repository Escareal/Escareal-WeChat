package com.github.wekite.loader.target

import com.github.wekite.constants.PackageNames

/**
 * Enumerates Android users that have WeChat installed and synchronizes the
 * selected targets to the Zygisk allow-list (`config.sh`).
 *
 * ColorOS system clone keeps the same package name `com.tencent.mm` under a
 * different Android user id. The Zygisk companion already keys targets by
 * `userId = uid / 100000`, so the selection here only needs user ids.
 *
 * This code only runs in the module's own (root-capable) settings process. The
 * runtime gate in the WeChat process stays inside the Zygisk companion.
 */
object WeChatTargets {

    const val CONFIG_SH = "/data/adb/modules/escareal_wechat/config.sh"

    data class Target(val userId: Int, val hasWeChat: Boolean)
    data class ScanResult(
        val rootGranted: Boolean,
        val userCount: Int,
        val targets: List<Target>,
    )

    /**
     * Root shell script: print ROOT/USERS markers, then one `userId<TAB>1|0`
     * line per Android user. Distinguishes no-root, no-user-space and no-WeChat.
     */
    fun enumScript(): String = buildString {
        append("if [ \"\$(id -u 2>/dev/null)\" = \"0\" ]; then echo ROOT=1; else echo ROOT=0; fi\n")
        append("users=\$(cmd user list 2>/dev/null | sed -n 's/.*UserInfo{\\([0-9][0-9]*\\):.*/\\1/p')\n")
        append("if [ -z \"\$users\" ]; then users=\$(pm list users 2>/dev/null | sed -n 's/.*UserInfo{\\([0-9][0-9]*\\):.*/\\1/p'); fi\n")
        append("if [ -z \"\$users\" ]; then users=\$(cmd package list users 2>/dev/null | sed -n 's/.*UserInfo{\\([0-9][0-9]*\\):.*/\\1/p'); fi\n")
        append("if [ -z \"\$users\" ]; then users=\$(dumpsys user 2>/dev/null | sed -n 's/.*UserInfo{\\([0-9][0-9]*\\):.*/\\1/p' | sort -u); fi\n")
        // ColorOS may hide the clone from user-service. Its per-user data dir is
        // still visible to root, so use it as an independent discovery source.
        append("for d in /data/user/* /data/user_de/*; do\n")
        append("  [ -d \"\$d/com.tencent.mm\" ] || continue\n")
        append("  uid=\${d##*/}\n")
        append("  case \"\$uid\" in ''|*[!0-9]*) continue;; esac\n")
        append("  users=\"\$users\n\$uid\"\n")
        append("done\n")
        append("if [ -d /data/data/com.tencent.mm ]; then users=\"\$users\n0\"; fi\n")
        append("users=\$(printf '%s\\n' \"\$users\" | sed '/^$/d' | sort -n -u)\n")
        append("if [ -z \"\$users\" ]; then echo USERS=0; exit 0; fi\n")
        append("echo \"USERS=\$(printf '%s\\n' \"\$users\" | wc -l)\"\n")
        append("for u in \$users; do\n")
        append("  has=0\n")
        append("  if pm list packages --user \"\$u\" ").append(PackageNames.WECHAT)
            .append(" 2>/dev/null | grep -q '^package:").append(PackageNames.WECHAT).append("'; then has=1; fi\n")
        append("  if [ \"\$has\" = 0 ] && cmd package list packages --user \"\$u\" ").append(PackageNames.WECHAT)
            .append(" 2>/dev/null | grep -q '^package:").append(PackageNames.WECHAT).append("'; then has=1; fi\n")
        append("  if [ \"\$has\" = 0 ] && [ -d \"/data/user/\$u/com.tencent.mm\" ]; then has=1; fi\n")
        append("  if [ \"\$has\" = 0 ] && [ -d \"/data/user_de/\$u/com.tencent.mm\" ]; then has=1; fi\n")
        append("  echo \"\$u\t\$has\"\n")
        append("done\n")
    }

    /** Parses the output of [enumScript] into a scan result. */
    fun parseScan(lines: List<String>): ScanResult {
        var rootGranted = false
        var userCount = 0
        val targets = buildList<Target> {
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.startsWith("ROOT=")) {
                    rootGranted = trimmed.substringAfter("ROOT=") == "1"
                    continue
                }
                if (trimmed.startsWith("USERS=")) {
                    userCount = trimmed.substringAfter("USERS=").toIntOrNull() ?: 0
                    continue
                }
                if (trimmed.isEmpty()) continue
                val parts = trimmed.split(Regex("\\s+"))
                val userId = parts.getOrNull(0)?.toIntOrNull() ?: continue
                add(Target(userId, parts.getOrNull(1) == "1"))
            }
        }
        return ScanResult(rootGranted, userCount, targets)
    }

    /**
     * Root shell script that refreshes the Zygisk target scan, then enables or
     * disables every detected WeChat user according to [selected].
     * Exits silently when the Zygisk module's config script is not installed.
     */
    fun syncScript(selected: Set<Int>, allTargets: List<Target>): String = buildString {
        append("CFG=\"").append(CONFIG_SH).append("\"\n")
        append("if [ ! -f \"\$CFG\" ]; then exit 0; fi\n")
        append("sh \"\$CFG\" refresh >/dev/null 2>&1\n")
        for (target in allTargets) {
            if (!target.hasWeChat) continue
            val enabled = if (target.userId in selected) 1 else 0
            append("sh \"\$CFG\" set ").append(target.userId).append(' ')
                .append(PackageNames.WECHAT).append(' ').append(enabled)
                .append(" >/dev/null 2>&1\n")
        }
    }

    /** Stable display label for a user id. */
    fun labelFor(userId: Int): String = if (userId == 0) "主微信" else "分身微信（用户 $userId）"
}
