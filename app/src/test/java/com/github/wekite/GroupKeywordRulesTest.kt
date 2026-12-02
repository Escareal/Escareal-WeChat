package com.github.wekite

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
}
