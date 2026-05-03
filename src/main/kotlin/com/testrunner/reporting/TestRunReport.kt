package com.testrunner.reporting

import com.testrunner.model.RequestResult
import kotlinx.serialization.Serializable

@Serializable
data class PhaseReport(
    val total: Int,
    val passed: Int,
    val failed: Int,
    val totalDurationMs: Long,
    val avgDurationMs: Long,
    val results: List<RequestResult>
)

@Serializable
data class TestRunReport(
    val timestamp: String,
    val overallPassed: Int,
    val overallTotal: Int,
    val phases: Map<String, PhaseReport>
)
