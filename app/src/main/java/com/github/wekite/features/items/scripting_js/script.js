/// <reference path="./globals.d.ts" />

function getCleanContent(content) {
    // Remove "wxid_xxx:\n" prefix in group chats
    var match = content.match(/^wxid_[^:]+:\n(.*)$/s);
    if (match) {
        return match[1];
    }
    return content;
}

function commandHelp(content) {
    var cmdName = content.substring(5).trim();

    if (cmdName === "help") {
        return (
            "命令: /help\n" +
            "功能: 输出命令帮助\n" +
            "用法: /help <命令>\n" +
            "参数:\n" +
            "1. 命令: 可选, 若不指定此参数则输出全部可用命令列表"
        );
    }

    if (cmdName === "changelog") {
        return (
            "命令: /changelog\n" +
            "功能: 输出更新内容\n" +
            "用法: /changelog\n" +
            "参数:\n" +
            "无"
        );
    }

    return (
        "可用命令 (可使用 /help <命令> 查看详细帮助):\n" +
        "/help\n" +
        "/changelog"
    );
}

function onLoad() {
    log.i("onLoad() triggered");
    const Toast = android.widget.Toast;
    const ctx = hostinfo.application;
    Toast.makeText(ctx, "脚本已加载!", Toast.LENGTH_SHORT).show();
}

function onMessage(talker, content, type, isSend) {
    log.i("onMessage() triggered");

    content = getCleanContent(content);

    if (content.startsWith("/help")) {
        return commandHelp(content);
    }

    if (content.startsWith("/changelog")) {
        return commmandChangelog();
    }

    if (
        content.startsWith("/time") ||
        content.startsWith("/kill") ||
        content.startsWith("/op") ||
        content.startsWith("/deop") ||
        content.startsWith("/ban") ||
        content.startsWith("/pardon") ||
        content.startsWith("/time")
    ) {
        return "bro这不是mc你发mc指令干甚么[骷髅]";
    }

    if (content.startsWith("/")) {
        return "暂不支持该命令，请等待开发者实现喵";
    }

    return null;
}
