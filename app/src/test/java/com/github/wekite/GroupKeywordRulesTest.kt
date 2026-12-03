package com.github.wekite

import com.github.wekite.features.items.chat.AntiRecallNoticeFormatter
import com.github.wekite.features.items.chat.RecallDeduplicator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GroupKeywordRulesTest {
    @Test
    fun recallDeduplicatorSerializesConcurrentCallbacksAndDoesNotMarkOnFailure() {
        val dedup = RecallDeduplicator(maxEntries = 4)
        val key = "room@chatroom" to 1001L
        val insertAttempts = java.util.concurrent.atomic.AtomicInteger(0)

        // Failure must propagate and leave the key uncompleted so a subsequent attempt can run.
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException::class.java) {
            dedup.runForKey(key) {
                insertAttempts.incrementAndGet()
                throw IllegalStateException("insert failed")
            }
        }
        assertEquals(1, insertAttempts.get())

        // Two concurrent threads for the same key: only one inserts, the other waits and gets ALREADY_COMPLETED.
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val outcomes = java.util.concurrent.CopyOnWriteArrayList<RecallDeduplicator.Outcome>()

        val t1 = Thread {
            outcomes.add(
                dedup.runForKey(key) {
                    insertAttempts.incrementAndGet()
                    entered.countDown()
                    release.await(2, java.util.concurrent.TimeUnit.SECONDS)
                },
            )
        }
        t1.start()
        assertTrue(entered.await(2, java.util.concurrent.TimeUnit.SECONDS))

        val t2 = Thread {
            outcomes.add(
                dedup.runForKey(key) {
                    insertAttempts.incrementAndGet()
                },
            )
        }
        t2.start()
        Thread.sleep(50)
        release.countDown()
        t1.join(2000)
        t2.join(2000)

        assertEquals(2, insertAttempts.get())
        assertEquals(
            setOf(RecallDeduplicator.Outcome.INSERTED_FIRST, RecallDeduplicator.Outcome.ALREADY_COMPLETED),
            outcomes.toSet(),
        )

        // Even with maxEntries = 1, a concurrent waiter on keyA must still see ALREADY_COMPLETED
        // after unrelated keyB evicts keyA from the completed LRU cache.
        val tinyDedup = RecallDeduplicator(maxEntries = 1)
        val keyA = "room@chatroom" to 2001L
        val keyB = "room@chatroom" to 2002L
        val insertsA = java.util.concurrent.atomic.AtomicInteger(0)
        val enteredA = java.util.concurrent.CountDownLatch(1)
        val releaseA = java.util.concurrent.CountDownLatch(1)
        val outcomesA = java.util.concurrent.CopyOnWriteArrayList<RecallDeduplicator.Outcome>()

        val waiterSetup = Thread {
            outcomesA.add(
                tinyDedup.runForKey(keyA) {
                    insertsA.incrementAndGet()
                    enteredA.countDown()
                    releaseA.await(2, java.util.concurrent.TimeUnit.SECONDS)
                },
            )
        }
        waiterSetup.start()
        assertTrue(enteredA.await(2, java.util.concurrent.TimeUnit.SECONDS))

        val waiterB = Thread {
            outcomesA.add(
                tinyDedup.runForKey(keyA) {
                    insertsA.incrementAndGet()
                },
            )
        }
        waiterB.start()
        Thread.sleep(40)
        // Evict cache via another key while keyA has an active waiter.
        tinyDedup.runForKey(keyB) {}
        releaseA.countDown()
        waiterSetup.join(2000)
        waiterB.join(2000)

        assertEquals(1, insertsA.get())
        assertEquals(
            setOf(RecallDeduplicator.Outcome.INSERTED_FIRST, RecallDeduplicator.Outcome.ALREADY_COMPLETED),
            outcomesA.toSet(),
        )
    }

    @Test
    fun antiRecallNoticeFormatterHandlesChineseAdjacencyBracesAndDollars() {
        assertFalse(AntiRecallNoticeFormatter.isValidPattern("   "))
        assertTrue(AntiRecallNoticeFormatter.isValidPattern($$"$sender撤回了消息"))

        assertEquals(
            "张三撤回：\$100 (\$sender)",
            AntiRecallNoticeFormatter.format(
                pattern = $$"$sender撤回：$content",
                markerMode = 0,
                sender = "张三",
                sendTimeText = "10:00",
                recallTimeText = "10:01",
                content = "\$100 (\$sender)",
            ),
        )
        assertEquals(
            "↶ 张三于10:01撤回",
            AntiRecallNoticeFormatter.format(
                pattern = $$"${sender}于${recallTime}撤回",
                markerMode = 1,
                sender = "张三",
                sendTimeText = "10:00",
                recallTimeText = "10:01",
                content = "hi",
            ),
        )
        assertEquals(
            "〔撤回〕 「张三」尝试撤回上一条消息 (已阻止)",
            AntiRecallNoticeFormatter.format(
                pattern = "   ",
                markerMode = 2,
                sender = "张三",
                sendTimeText = "10:00",
                recallTimeText = "10:01",
                content = "hi",
            ),
        )
    }
}
