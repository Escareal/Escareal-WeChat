package com.github.wekite

import com.github.wekite.features.items.chat.AntiRecallNoticeFormatter
import com.github.wekite.features.items.chat.GroupKeywordRules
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

        val oversized = "member:\n" + "a".repeat(GroupKeywordRules.MAX_RAW_CONTENT_LENGTH + 1)
        assertEquals(
            null,
            GroupKeywordRules.extractMatchableText(GroupKeywordRules.MSG_TYPE_TEXT, oversized, includeQuote = true),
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
