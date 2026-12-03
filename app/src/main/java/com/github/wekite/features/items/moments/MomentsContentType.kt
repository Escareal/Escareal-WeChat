package com.github.wekite.features.items.moments

enum class MomentsContentType(val typeId: Int, val displayName: String) {
    IMAGE(1, "图文"),
    TEXT(2, "纯文字"),
    LINK(3, "链接"),
    MUSIC(4, "音乐"),
    VIDEO_LINK(5, "视频链接"),
    VIDEO(15, "视频"),
    FINDER(28, "视频号"),
    UNKNOWN(0, "未知");

    companion object {
        val allTypeIds: Set<Int> get() = entries.map { it.typeId }.toSet()
        fun fromId(id: Int): MomentsContentType? = entries.firstOrNull { it.typeId == id }
    }
}
