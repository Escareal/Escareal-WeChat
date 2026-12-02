package com.github.wekite

import com.github.wekite.features.api.update.UpdateTransferRange
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class UpdateTransferRangeTest {
    @Test
    fun acceptsCompleteRemainderWithOrWithoutContentLength() {
        assertEquals(100L, UpdateTransferRange.completeSize("bytes 40-99/100", 40, 60))
        assertEquals(100L, UpdateTransferRange.completeSize("bytes 40-99/100", 40, 0))
    }

    @Test
    fun rejectsAbsentMisalignedTruncatedOrOversizedResponses() {
        assertThrows(IllegalStateException::class.java) {
            UpdateTransferRange.completeSize(null, 40, 60)
        }
        assertThrows(IllegalArgumentException::class.java) {
            UpdateTransferRange.completeSize("bytes 41-99/100", 40, 59)
        }
        assertThrows(IllegalArgumentException::class.java) {
            UpdateTransferRange.completeSize("bytes 40-98/100", 40, 59)
        }
        assertThrows(IllegalArgumentException::class.java) {
            UpdateTransferRange.completeSize("bytes 40-99/100", 40, 61)
        }
    }
}
