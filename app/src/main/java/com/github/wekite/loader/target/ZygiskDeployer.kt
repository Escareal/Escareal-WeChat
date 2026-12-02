package com.github.wekite.loader.target

import android.content.Context
import com.topjohnwu.superuser.Shell
import java.io.File
import java.util.zip.ZipFile

/**
 * Deploys the bundled Zygisk module into `/data/adb/modules/escareal_wechat`
 * (or `modules_update` for an update) using the KernelSU/Magisk module
 * convention. Every root write is explicit and initiated from the settings UI.
 *
 * The single APK embeds the module install tree in `assets/zygisk-module` and
 * copies its own installed APK as the payload, so the user never installs a
 * separate ZIP.
 */
object ZygiskDeployer {

    const val MODULE_ID = "escareal_wechat"
    const val MODULE_DIR = "/data/adb/modules/$MODULE_ID"
    const val MODULE_UPDATE_DIR = "/data/adb/modules_update/$MODULE_ID"
    const val STATE_DIR = "/data/adb/$MODULE_ID"
    const val BACKUP_DIR = "$STATE_DIR/backup"

    /** Assets bundled by scripts/build-private-windows.ps1, relative paths. */
    private val ASSET_FILES = listOf(
        "module.prop",
        "config.sh",
        "post-fs-data.sh",
        "service.sh",
        "action.sh",
        "uninstall.sh",
        "webroot/index.html",
        "webroot/css/app.css",
        "webroot/js/app.js",
        "webroot/js/bridge.js",
        "zygisk/arm64-v8a.so",
        "zygisk/armeabi-v7a.so",
    )

    data class Status(
        val installed: Boolean,
        val updatePending: Boolean,
        val disabled: Boolean,
        val rootGranted: Boolean,
        val zygiskProvider: String?,
        val zygiskModuleId: String?,
        val zygiskEnabled: Boolean,
        val zygiskRunning: Boolean,
        val version: String?,
        val versionCode: String?,
    )

    /** Files/operations shown to the user before any root write. */
    fun filePlan(): String = buildString {
        for (rel in ASSET_FILES) {
            append(MODULE_DIR).append('/').append(rel).append('\n')
        }
        append(MODULE_DIR).append("/payload/wekite.apk\n")
        append(MODULE_DIR).append("/payload/classes*.dex\n")
        append(MODULE_DIR).append("/payload/dex.list\n")
    }

    /**
     * Extracts bundled assets plus the installed APK's DEX payload into
     * [context].cacheDir/zygisk-stage. Runs without root; the resulting tree is
     * copied into the module directory by [deployScript].
     */
    fun stage(context: Context): Result<File> = runCatching {
        val stageDir = File(context.cacheDir, "zygisk-stage")
        if (stageDir.exists()) stageDir.deleteRecursively()
        stageDir.mkdirs()

        for (rel in ASSET_FILES) {
            val target = File(stageDir, rel)
            target.parentFile?.mkdirs()
            context.assets.open("zygisk-module/$rel").use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }

        // Payload = this APK itself, copied into the module tree.
        val sourceApk = File(context.applicationInfo.sourceDir)
        val payloadDir = File(stageDir, "payload")
        payloadDir.mkdirs()
        sourceApk.copyTo(File(payloadDir, "wekite.apk"), overwrite = true)

        extractDexPayload(sourceApk, payloadDir)
        stageDir
    }

    private fun extractDexPayload(apk: File, payloadDir: File) {
        val dexList = mutableListOf<String>()
        ZipFile(apk).use { zip ->
            val entries = zip.entries().asSequence()
                .filter { it.name == "classes.dex" || it.name.matches(Regex("classes\\d+\\.dex")) }
                .sortedBy {
                    if (it.name == "classes.dex") 1 else
                        it.name.removePrefix("classes").removeSuffix(".dex").toIntOrNull() ?: Int.MAX_VALUE
                }
                .toList()
            for (entry in entries) {
                val target = File(payloadDir, entry.name)
                zip.getInputStream(entry).use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                dexList.add(entry.name)
            }
        }
        File(payloadDir, "dex.list").writeText(dexList.joinToString("\n") + "\n")
    }

    /** Root script: stage the tree, roll back on failure, keep a backup. */
    fun deployScript(stageDir: File): String {
        val stage = stageDir.absolutePath
        return """
            MOD="$MODULE_DIR"
            MODUP="$MODULE_UPDATE_DIR"
            ST="$stage"
            BK="$BACKUP_DIR/backup-~(date +%s)"
            [ ! -L "~MOD" ] || { echo "E:MODULE_IS_SYMLINK"; exit 10; }
            [ ! -L "~MODUP" ] || { echo "E:MODULE_UPDATE_IS_SYMLINK"; exit 10; }
            for f in module.prop config.sh post-fs-data.sh service.sh action.sh uninstall.sh webroot/index.html webroot/css/app.css webroot/js/app.js webroot/js/bridge.js zygisk/arm64-v8a.so zygisk/armeabi-v7a.so payload/wekite.apk payload/dex.list; do
              [ -s "~ST/~f" ] || { echo "E:MISSING ~f"; exit 13; }
            done
            grep -q '^id=escareal_wechat$' "~ST/module.prop" || { echo "E:BAD_MODULE_PROP"; exit 13; }
            mkdir -p "$STATE_DIR"
            IS_UPDATE=0
            if [ -d "~MOD" ]; then
              IS_UPDATE=1
              rm -rf "~BK"
              cp -a "~MOD" "~BK" || { echo "E:BACKUP_FAIL"; exit 11; }
              rm -rf "~MODUP"
              mkdir -p "~MODUP"
              cp -a "~ST/." "~MODUP/" || { echo "E:STAGE_FAIL"; rm -rf "~MODUP"; exit 12; }
              TARGET="~MODUP"
            else
              rm -rf "~MOD"
              mkdir -p "~MOD"
              cp -a "~ST/." "~MOD/" || { echo "E:STAGE_FAIL"; rm -rf "~MOD"; [ -d "~BK" ] && cp -a "~BK" "~MOD"; exit 12; }
              TARGET="~MOD"
            fi
            chown -R 0:0 "~TARGET"
            chmod 0755 "~TARGET/config.sh" "~TARGET/post-fs-data.sh" "~TARGET/service.sh" "~TARGET/action.sh" "~TARGET/uninstall.sh"
            chmod 0644 "~TARGET/module.prop"
            find "~TARGET/zygisk" -type f -exec chmod 0644 {} \;
            find "~TARGET/zygisk" -type d -exec chmod 0755 {} \;
            find "~TARGET/payload" -type f -exec chmod 0644 {} \;
            find "~TARGET/payload" -type d -exec chmod 0755 {} \;
            for f in module.prop config.sh zygisk/arm64-v8a.so zygisk/armeabi-v7a.so payload/wekite.apk payload/dex.list; do
              cmp -s "~ST/~f" "~TARGET/~f" || {
                if [ "~IS_UPDATE" = "1" ]; then rm -rf "~MODUP"; else rm -rf "~MOD"; [ -d "~BK" ] && cp -a "~BK" "~MOD"; fi
                echo "E:VERIFY_FAIL ~f"; exit 14
              }
            done
            echo "OK target=~TARGET update=~IS_UPDATE"
        """.trimIndent().replace("~", "\$")
    }

    fun disableScript(): String = "touch '$MODULE_DIR/disable'"
    fun enableScript(): String = "rm -f '$MODULE_DIR/disable'"

    /** Removes only this project's incomplete update staging, if present. */
    fun cleanupPartialScript(): String = """
        MOD="$MODULE_DIR"
        MODUP="$MODULE_UPDATE_DIR"
        [ ! -L "~MOD" ] || { echo "E:MODULE_IS_SYMLINK"; exit 10; }
        [ ! -L "~MODUP" ] || { echo "E:MODULE_UPDATE_IS_SYMLINK"; exit 10; }
        if [ -d "~MODUP" ]; then rm -rf "~MODUP"; echo "removed incomplete update staging"; fi
        if [ -d "~MOD" ] && ! grep -q '^id=escareal_wechat$' "~MOD/module.prop" 2>/dev/null; then
          rm -rf "~MOD"
          echo "removed incomplete module directory"
        fi
        echo "OK cleanup complete"
    """.trimIndent().replace("~", "\$")

    fun uninstallScript(context: Context): String {
        val cleanup = context.assets.open("zygisk-module/uninstall.sh")
            .bufferedReader().use { it.readText() }
        val markForRemoval = """
            for slot in "$MODULE_DIR" "$MODULE_UPDATE_DIR"; do
              [ ! -L "~slot" ] || { echo "E:MODULE_IS_SYMLINK"; exit 10; }
              [ -d "~slot" ] || continue
              [ ! -L "~slot/module.prop" ] && grep -qx 'id=escareal_wechat' "~slot/module.prop" ||
                { echo "E:BAD_MODULE_PROP"; exit 13; }
              [ ! -L "~slot/disable" ] && [ ! -L "~slot/remove" ] || exit 10
              touch "~slot/disable" "~slot/remove" || exit 11
            done
        """.trimIndent().replace("~", "\$")
        return "$markForRemoval\n(\n$cleanup\n) || exit 12\necho 'OK Escareal state cleared; reboot to complete module removal'"
    }

    fun statusScript(): String = """
        MOD="$MODULE_DIR"
        MODUP="$MODULE_UPDATE_DIR"
        if [ "\$(id -u 2>/dev/null)" = "0" ]; then echo "ROOT=1"; else echo "ROOT=0"; fi
        [ -d "~MOD" ] && echo "MOD=1" || echo "MOD=0"
        [ -d "~MODUP" ] && echo "MODUP=1" || echo "MODUP=0"
        [ -f "~MOD/disable" ] && echo "DISABLED=1" || echo "DISABLED=0"
        if [ -f "~MOD/module.prop" ]; then grep -E '^(name|version|versionCode)=' "~MOD/module.prop" || true; fi
        ZPROV=""
        ZID=""
        ZEN=0
        for p in /data/adb/modules/*/module.prop /data/adb/modules_update/*/module.prop; do
          [ -f "~p" ] || continue
          id=\$(sed -n 's/^id=//p' "~p" | head -n 1)
          name=\$(sed -n 's/^name=//p' "~p" | head -n 1)
          dir=~{p%/module.prop}
          disabled=0
          [ -f "~dir/disable" ] && disabled=1
          [ -f "~dir/remove" ] && disabled=1
          case "~id" in
            zygisksu|zygisk_next|zygisk-next|zygisk_shamiko|rezygisk|zygiskd|zygiskonksu|zygisk) found=1 ;;
            *) found=0 ;;
          esac
          if [ "~found" != "1" ]; then
            case "~name" in
              *Zygisk*|*zygisk*|*ZYGISK*) found=1 ;;
              *) found=0 ;;
            esac
          fi
          if [ "~found" = "1" ]; then
            ZPROV="~name"
            ZID="~id"
            ZEN=1
            [ "~disabled" = "1" ] && ZEN=0
            break
          fi
        done
        ZRUN=0
        if command -v pidof >/dev/null 2>&1; then
          pidof zygiskd zygiskd64 zygisksu >/dev/null 2>&1 && ZRUN=1
        else
          ps -A 2>/dev/null | grep -E 'zygiskd|zygisksu' | grep -v grep >/dev/null && ZRUN=1
        fi
        echo "ZPROVIDER=~ZPROV"
        echo "ZID=~ZID"
        echo "ZENABLED=~ZEN"
        echo "ZRUNNING=~ZRUN"
    """.trimIndent().replace("~", "\$")

    fun parseStatus(lines: List<String>): Status {
        var installed = false
        var updatePending = false
        var disabled = false
        var rootGranted = false
        var zygiskProvider: String? = null
        var zygiskModuleId: String? = null
        var zygiskEnabled = false
        var zygiskRunning = false
        var version: String? = null
        var versionCode: String? = null
        for (line in lines) {
            when {
                line.startsWith("ROOT=") -> rootGranted = line.substringAfter("ROOT=").trim() == "1"
                line.startsWith("MOD=") -> installed = line.substringAfter("MOD=").trim() == "1"
                line.startsWith("MODUP=") -> updatePending = line.substringAfter("MODUP=").trim() == "1"
                line.startsWith("DISABLED=") -> disabled = line.substringAfter("DISABLED=").trim() == "1"
                line.startsWith("ZPROVIDER=") -> zygiskProvider = line.substringAfter("ZPROVIDER=").trim().ifBlank { null }
                line.startsWith("ZID=") -> zygiskModuleId = line.substringAfter("ZID=").trim().ifBlank { null }
                line.startsWith("ZENABLED=") -> zygiskEnabled = line.substringAfter("ZENABLED=").trim() == "1"
                line.startsWith("ZRUNNING=") -> zygiskRunning = line.substringAfter("ZRUNNING=").trim() == "1"
                line.startsWith("version=") -> version = line.substringAfter("version=").trim()
                line.startsWith("versionCode=") -> versionCode = line.substringAfter("versionCode=").trim()
            }
        }
        return Status(
            installed, updatePending, disabled, rootGranted,
            zygiskProvider, zygiskModuleId, zygiskEnabled, zygiskRunning,
            version, versionCode,
        )
    }
}
