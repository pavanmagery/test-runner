package com.testrunner.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
enum class ExecutionMode { SEQUENTIAL, CONCURRENT }

@Serializable
data class RunnerConfig(
    val authMode: ExecutionMode = ExecutionMode.SEQUENTIAL,
    val clearingMode: ExecutionMode = ExecutionMode.SEQUENTIAL,
    val concurrentSeats: Int = 4,
    val authCurlTemplateFile: String = "/config/auth_request.curl",
    val clearingCurlTemplateFile: String = "/config/clearing_advice.curl",
    val timeoutSeconds: Int = 30,
    val resultsFile: String = "/results/test_results.json"
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun load(path: String): RunnerConfig {
            val file = File(path)
            require(file.exists()) { "Runner config file not found: $path" }
            require(file.canRead()) { "Runner config file is not readable: $path" }
            return try {
                json.decodeFromString(file.readText())
            } catch (e: Exception) {
                throw IllegalArgumentException("Failed to parse runner config at '$path': ${e.message}", e)
            }
        }
    }

    /**
     * Returns a copy of this config with values overridden by CLI arguments.
     *
     * Accepted mode values: SEQ / SEQUENTIAL | PAR / CONCURRENT (case-insensitive)
     */
    fun applyOverrides(args: Map<String, String>): RunnerConfig {
        fun parseMode(key: String, value: String): ExecutionMode = when (value.uppercase()) {
            "SEQ", "SEQUENTIAL"  -> ExecutionMode.SEQUENTIAL
            "PAR", "CONCURRENT"  -> ExecutionMode.CONCURRENT
            else -> throw IllegalArgumentException(
                "Invalid value '$value' for $key. Use SEQ or PAR."
            )
        }
        return copy(
            authMode      = args["--auth-mode"]?.let  { parseMode("--auth-mode",  it) } ?: authMode,
            clearingMode  = args["--clear-mode"]?.let { parseMode("--clear-mode", it) } ?: clearingMode,
            concurrentSeats = args["--seats"]?.toIntOrNull() ?: concurrentSeats
        )
    }
}
