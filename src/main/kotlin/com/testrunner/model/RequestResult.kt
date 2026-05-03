package com.testrunner.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class RequestResult(
    val index: Int,
    val phase: Phase,
    val cardId: String,
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val durationMs: Long,
    val error: String? = null
) {
    /** curl exit code 0 means the request was sent and a response received. */
    @Transient
    val success: Boolean = exitCode == 0

    /**
     * If the curl template ends with -w "\n%{http_code}", the last line of stdout
     * will be the HTTP status code.  This property attempts to extract it.
     */
    @Transient
    val httpStatus: Int? = stdout
        .trimEnd()
        .lines()
        .lastOrNull()
        ?.trim()
        ?.toIntOrNull()
        ?.takeIf { it in 100..599 }
}
