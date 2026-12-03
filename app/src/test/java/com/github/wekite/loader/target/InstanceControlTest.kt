package com.github.wekite.loader.target

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class InstanceControlTest {
    @Test fun separatesInstalledEnabledAndLoaded() {
        val items = InstanceControl.parse(listOf("0\t1\t1\t0", "999\t0\t0\t1"))
        assertEquals(2, items.size)
        assertTrue(items[0].installedConfirmed)
        assertFalse(items[0].loaded)
        assertFalse(items[1].installedConfirmed)
        assertTrue(items[1].loaded)
        assertFalse(items[1].enabled)
    }
    @Test fun rejectsMalformedIdentitiesAndStates() {
        assertTrue(InstanceControl.parse(listOf("-1\t1\t1\t1", "21475\t1\t1\t1",
            "0;id\t1\t1\t1", "0\t1\ttrue\t1", "0\t1\t1\t1\textra")).isEmpty())
    }
    @Test fun deDuplicatesAndSorts() {
        val list = InstanceControl.parse(listOf("999\t1\t1\t0", "0\t1\t0\t0", "999\t1\t1\t0"))
        assertEquals(listOf(0, 999), list.map { it.userId })
    }
    @Test fun scriptIsFixedAndScanDoesNotMutate() {
        val scan = InstanceControl.script()
        assertFalse(scan.contains("su "))
        assertFalse(scan.contains("rm -"))
        assertTrue(scan.contains("grep -qx 'package:com.tencent.mm'"))
        val set = InstanceControl.script(999, false)
        assertTrue(set.contains("""su "${'$'}owner" -c"""))
        java.io.File("build/instance-control-set.sh").also { it.parentFile?.mkdirs(); it.writeText(set) }
        java.io.File("build/instance-control-scan.sh").writeText(scan)
        assertTrue(set.contains("com.tencent.mm/files/escareal_wechat"))
        assertFalse(set.contains("§"))
        assertFalse(set.contains("app_qqprotect"))
    }
    @Test fun rejectsOutOfRangeMutation() {
        assertThrows(IllegalArgumentException::class.java) { InstanceControl.script(-1, false) }
    }

    @Test fun parsesExtendedMultiUserInjectionStatesTruthfully() {
        val items = InstanceControl.parse(
            listOf(
                "0\t1\t1\t1\t1\t1\tLibXposed",
                "999\t1\t1\t0\t1\t1\tFakeLoader",
                "10\t1\t0\t0\t0\t0\t-",
            ),
        )
        assertEquals(listOf(0, 10, 999), items.map { it.userId })

        val main = items[0]
        assertTrue(main.installedConfirmed)
        assertTrue(main.enabled)
        assertTrue(main.loaded)
        assertTrue(main.running)
        assertTrue(main.menuReady)
        assertEquals("LibXposed", main.loaderName)

        // Running clone that is NOT injected must NEVER report menuReady or loaderName
        val clone999 = items[2]
        assertTrue(clone999.installedConfirmed)
        assertTrue(clone999.enabled)
        assertFalse(clone999.loaded)
        assertTrue(clone999.running)
        assertFalse(clone999.menuReady)
        assertEquals("", clone999.loaderName)

        // Stopped secondary user with module disabled
        val user10 = items[1]
        assertFalse(user10.enabled)
        assertFalse(user10.running)
        assertFalse(user10.loaded)
    }

    @Test fun distinguishesMainAndColorOsCloneByUserId() {
        assertFalse(WeChatTargets.isSecondaryUser(0))
        assertTrue(WeChatTargets.isSecondaryUser(999))
        assertTrue(WeChatTargets.isColorOsCloneUser(999))
        assertFalse(WeChatTargets.isColorOsCloneUser(10))
        assertTrue(WeChatTargets.labelFor(0).contains("User 0"))
        assertTrue(WeChatTargets.labelFor(999).contains("ColorOS"))
        assertTrue(WeChatTargets.labelFor(999).contains("999"))
        assertTrue(WeChatTargets.labelFor(10).contains("多用户微信"))
    }

    @Test fun scanScriptChecksPerUserProcessAndSymlinkSafeUser0Path() {
        val scan = InstanceControl.script()
        assertTrue(scan.contains("if [ \"\$u\" = 0 ] && [ -L /data/user/0 ]; then base=/data/data/com.tencent.mm; fi"))
        assertTrue(scan.contains("for p in /proc/[0-9]*; do"))
        assertTrue(scan.contains("((puid / 100000))"))
        assertTrue(scan.contains("read uid pid tick mready rloader rest"))
    }
}
