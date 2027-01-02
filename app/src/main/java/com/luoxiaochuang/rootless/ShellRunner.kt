package com.luoxiaochuang.rootless

/**
 * Runs a command through /system/bin/sh inside the Shizuku user-service process.
 * The caller decides what to run; the returned text always starts with "exit=<code>".
 */
object ShellRunner {
    fun exec(command: String): String {
        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val exitCode = process.waitFor()
            "exit=$exitCode\n$output"
        } catch (throwable: Throwable) {
            "exit=127\n${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}"
        }
    }
}
