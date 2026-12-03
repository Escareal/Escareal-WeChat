package com.github.wekite

import com.github.wekite.features.items.chat.AntiRecallNoticeFormatter
import com.github.wekite.features.items.chat.GroupKeywordRules
import com.github.wekite.features.items.chat.RecallDeduplicator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GroupKeywordRulesTest {
    @Test
    fun mutedRoomsOnlyMatchImportantRulesAndUnsafeRegexIsRejected() {
        val rules = GroupKeywordRules.parse(setOf(
            "team@chatroom\t包含\t普通",
            "team@chatroom\t重要正则\t事件[0-9]+",
            "team@chatroom\t正则\t(a+)+",
        )).getValue("team@chatroom")
        assertEquals(2, rules.size)
        assertFalse(GroupKeywordRules.matches(rules, "普通", onlyImportant = true))
        assertTrue(GroupKeywordRules.matches(rules, "sender:\n事件123", onlyImportant = true))
        assertFalse(GroupKeywordRules.matches(rules, "事件123之后", onlyImportant = true))
    }

    @Test
    fun matchModesRespectSenderHeaderAndRoom() {
        val rules = GroupKeywordRules.parse(setOf(
            "first@chatroom\t完全\tMeeting",
            "second@chatroom\t包含\t会议",
            "not-a-group\t包含\t会议",
        ))
        assertEquals(2, rules.size)
        assertTrue(GroupKeywordRules.matches(rules.getValue("first@chatroom"), "member:\nmeeting"))
        assertFalse(GroupKeywordRules.matches(rules.getValue("first@chatroom"), "member:\nmeeting today"))
        assertTrue(GroupKeywordRules.matches(rules.getValue("second@chatroom"), "今天有会议"))
        assertFalse(GroupKeywordRules.matches(rules.getValue("second@chatroom"), "会议:\n其他内容"))
    }

    @Test
    fun quietHoursSupportOvernightAndDaytimeRanges() {
        val overnight = GroupKeywordRules.parseQuietHours("23-8")
        assertEquals(GroupKeywordRules.QuietHours(23, 8), overnight)
        assertTrue(GroupKeywordRules.isInQuietHours(23, overnight))
        assertTrue(GroupKeywordRules.isInQuietHours(0, overnight))
        assertTrue(GroupKeywordRules.isInQuietHours(7, overnight))
        assertFalse(GroupKeywordRules.isInQuietHours(8, overnight))
        assertFalse(GroupKeywordRules.isInQuietHours(15, overnight))

        val daytime = GroupKeywordRules.parseQuietHours("12~14")
        assertEquals(GroupKeywordRules.QuietHours(12, 14), daytime)
        assertTrue(GroupKeywordRules.isInQuietHours(12, daytime))
        assertTrue(GroupKeywordRules.isInQuietHours(13, daytime))
        assertFalse(GroupKeywordRules.isInQuietHours(14, daytime))

        assertEquals(null, GroupKeywordRules.parseQuietHours(""))
        assertEquals(null, GroupKeywordRules.parseQuietHours("24-8"))
        assertEquals(null, GroupKeywordRules.parseQuietHours("8-8"))
        assertEquals(null, GroupKeywordRules.parseQuietHours("abc"))
    }

    @Test
    fun quoteMessageExtractionRespectsFlagTypeAndXmlEscapes() {
        val quoteXml = "member:\n<msg><appmsg><title>收到 &amp; 紧急通知</title><type>57</type></appmsg></msg>"
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, quoteXml, includeQuote = false),
        )
        assertEquals(
            "收到 & 紧急通知",
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, quoteXml, includeQuote = true),
        )
        val nonQuoteAppXml = "member:\n<msg><appmsg><title>链接标题</title><type>5</type></appmsg></msg>"
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, nonQuoteAppXml, includeQuote = true),
        )

        val cdataXml = "member:\n<msg><appmsg><title><![CDATA[A &amp; B]]></title><type>57</type></appmsg></msg>"
        assertEquals(
            "A &amp; B",
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, cdataXml, includeQuote = true),
        )

        val nestedReferXml = "member:\n<msg><appmsg><refermsg><title>旧消息</title><type>57</type></refermsg><title>新回复</title><type>5</type></appmsg></msg>"
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, nestedReferXml, includeQuote = true),
        )

        val nestedValidQuoteXml = "member:\n<msg><appmsg><refermsg><title>旧消息</title><type>1</type></refermsg><title>顶层回复</title><type>57</type></appmsg></msg>"
        assertEquals(
            "顶层回复",
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, nestedValidQuoteXml, includeQuote = true),
        )

        // CDATA containing spoofed <type>57</type> on a non-quote appmsg must NOT match.
        val spoofedCdataTypeXml = "member:\n<msg><appmsg><title><![CDATA[紧急 <type>57</type>]]></title><type>5</type></appmsg></msg>"
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, spoofedCdataTypeXml, includeQuote = true),
        )

        // CDATA containing literal </title> and <refermsg> must be preserved intact on real quote appmsg.
        val trickyCdataXml = "member:\n<msg><appmsg><title><![CDATA[文本 </title><refermsg>保留</refermsg>]]></title><type>57</type></appmsg></msg>"
        assertEquals(
            "文本 </title><refermsg>保留</refermsg>",
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, trickyCdataXml, includeQuote = true),
        )

        // DTD declarations must be rejected safely.
        val dtdXml = "member:\n<!DOCTYPE msg [<!ENTITY xxe \"secret\">]><msg><appmsg><title>&xxe;</title><type>57</type></appmsg></msg>"
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, dtdXml, includeQuote = true),
        )

        // Unexpected root element must not match.
        val unexpectedRootXml = "member:\n<other><appmsg><title>误入</title><type>57</type></appmsg></other>"
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_APP, unexpectedRootXml, includeQuote = true),
        )

        val oversized = "member:\n" + "a".repeat(GroupKeywordRules.MAX_RAW_CONTENT_LENGTH + 1)
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_TEXT, oversized, includeQuote = true),
        )
    }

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
    fun excludeTermsAndSendersSuppressMatchesSafely() {
        assertEquals("bot_01", GroupKeywordRules.extractGroupSender("bot_01:\n紧急广告通知"))
        assertEquals(null, GroupKeywordRules.extractGroupSender("没有前缀的纯文本"))
        assertEquals(null, GroupKeywordRules.extractGroupSender("invalid sender!:\n正文"))

        val terms = GroupKeywordRules.parseExcludeTerms(setOf(" 广告 ", "推广", "bad\u0000term", ""))
        assertEquals(setOf("广告", "推广"), terms)

        val senders = GroupKeywordRules.parseExcludedSenders(setOf(" bot_01 ", "invalid id!", ""))
        assertEquals(setOf("bot_01"), senders)

        assertTrue(GroupKeywordRules.isExcluded("今天有广告会议", "alice", terms, senders))
        assertTrue(GroupKeywordRules.isExcluded("今天有会议", "bot_01", terms, senders))
        assertFalse(GroupKeywordRules.isExcluded("今天有会议", "alice", terms, senders))
        assertFalse(GroupKeywordRules.isExcluded("今天有会议", null, terms, senders))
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
