package com.github.wekite

import com.github.wekite.features.api.update.PublicReleaseAddress
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PublicReleaseAddressTest {
    @Test
    fun acceptsAssetsOnlyFromTheBoundRepositoryAndTag() {
        val asset = "Escareal-ARM64.apk"
        val base = "https://github.com/TestOwner/TestReleases/releases/download"
        fun accepts(url: String) = PublicReleaseAddress.matchesAsset("TestOwner/TestReleases", "v1.0.1", asset, url)

        assertTrue(accepts("$base/v1.0.1/$asset"))
        assertFalse(accepts("$base/v1.0.2/$asset"))
        assertFalse(accepts("$base/v1.0.1/$asset#fragment"))
        assertFalse(accepts("$base/v1.0.1/$asset?redirect=x"))
        assertFalse(accepts("$base/v1.0.1/../$asset"))
        assertFalse(accepts("https://github.com/TestOwner/PrivateSource/releases/download/v1.0.1/$asset"))
    }
}
