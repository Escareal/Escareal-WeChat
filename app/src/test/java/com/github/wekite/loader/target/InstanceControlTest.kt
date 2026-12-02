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
}
