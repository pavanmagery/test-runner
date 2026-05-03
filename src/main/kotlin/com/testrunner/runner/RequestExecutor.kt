package com.testrunner.runner

import com.testrunner.model.Phase
import com.testrunner.model.RequestResult
import java.util.concurrent.TimeUnit

/**
 * Executes a single curl command in a subprocess and captures its output.
 *
 * stdout and stderr are consumed on separate threads to prevent the subprocess
 * from blocking when one of the OS pipe buffers fills up.
 */
class RequestExecutor(private val timeoutSeconds: Int) {

    fun execute(index: Int, phase: Phase, cardId: String, command: String): RequestResult {
        val startTime = System.currentTimeMillis()

        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(false)
                .start()

            // Read stdout and stderr concurrently to avoid pipe-buffer deadlock.
            var stdout = ""
            var stderr = ""
            val stdoutThread = Thread({ stdout = process.inputStream.bufferedReader().readText() }, "stdout-reader")
            val stderrThread = Thread({ stderr = process.errorStream.bufferedReader().readText() }, "stderr-reader")
            stdoutThread.start()
            stderrThread.start()

            val completed = process.waitFor(timeoutSeconds.toLong(), TimeUnit.SECONDS)
            val durationMs = System.currentTimeMillis() - startTime

            if (!completed) {
                process.destroyForcibly()
                stdoutThread.join(500)
                stderrThread.join(500)
                RequestResult(
                    index     = index,
                    phase     = phase,
                    cardId    = cardId,
                    exitCode  = -1,
                    stdout    = stdout,
                    stderr    = "Process timed out after ${timeoutSeconds}s",
                    durationMs = durationMs,
                    error     = "Timeout"
                )
            } else {
                // Wait for readers to finish draining, bounded by the same timeout.
                stdoutThread.join(timeoutSeconds * 1000L)
                stderrThread.join(timeoutSeconds * 1000L)
                RequestResult(
                    index     = index,
                    phase     = phase,
                    cardId    = cardId,
                    exitCode  = process.exitValue(),
                    stdout    = stdout,
                    stderr    = stderr,
                    durationMs = durationMs
                )
            }
        } catch (e: Exception) {
            RequestResult(
                index     = index,
                phase     = phase,
                cardId    = cardId,
                exitCode  = -1,
                stdout    = "",
                stderr    = e.message ?: "Unknown error",
                durationMs = System.currentTimeMillis() - startTime,
                error     = e.message
            )
        }
    }
}
