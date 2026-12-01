package com.github.wekite.utils.crash

object CrashInfoCollector {
    fun collectCrashInfo(throwable: Throwable): String = buildString {
        appendLine("Crash Type: JAVA")
        throwable.stackTrace.asSequence()
            .filter { it.className.startsWith("com.github.wekite.") }
            .take(24)
            .forEach { appendLine("${it.className}.${it.methodName}:${it.lineNumber}") }
    }
}
