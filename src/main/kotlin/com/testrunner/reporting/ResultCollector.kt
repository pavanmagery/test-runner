package com.testrunner.reporting

import com.testrunner.model.Phase
import com.testrunner.model.RequestResult
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant

class ResultCollector(private val resultsFilePath: String) {

    private val phaseResults = linkedMapOf<Phase, List<RequestResult>>()
    private val json = Json { prettyPrint = true }

    fun addPhaseResults(phase: Phase, results: List<RequestResult>) {
        phaseResults[phase] = results
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Console summary
    // ─────────────────────────────────────────────────────────────────────────

    fun printSummary() {
        val divider = "─".repeat(70)
        val header  = "═".repeat(70)

        println("╔$header╗")
        println("║${"  TEST RUN SUMMARY".padEnd(70)}║")
        println("╚$header╝")

        for ((phase, results) in phaseResults) {
            val passed   = results.count { it.success }
            val failed   = results.size - passed
            val totalMs  = results.sumOf { it.durationMs }
            val avgMs    = if (results.isNotEmpty()) totalMs / results.size else 0

            println()
            println("  ${phase.name} PHASE")
            println("  Passed: $passed  Failed: $failed  Total: ${results.size}" +
                    "  |  Avg: ${avgMs}ms  Total time: ${totalMs}ms")
            println("  $divider")
            println("  ${"#".padEnd(5)} ${"Card ID".padEnd(22)} ${"Status".padEnd(8)} ${"HTTP".padEnd(6)} ${"Duration".padEnd(10)} Error")
            println("  $divider")

            results.sortedBy { it.index }.forEach { r ->
                val status   = if (r.success) "PASS" else "FAIL"
                val http     = r.httpStatus?.toString() ?: "-"
                val errorMsg = r.error?.take(30) ?: ""
                println(
                    "  ${(r.index + 1).toString().padEnd(5)}" +
                    " ${r.cardId.take(22).padEnd(22)}" +
                    " ${status.padEnd(8)}" +
                    " ${http.padEnd(6)}" +
                    " ${"${r.durationMs}ms".padEnd(10)}" +
                    " $errorMsg"
                )
                // Print stderr snippet for failed requests
                if (!r.success && r.stderr.isNotBlank()) {
                    println("        stderr: ${r.stderr.lines().firstOrNull()?.take(60)}")
                }
            }
            println("  $divider")
        }

        val all     = phaseResults.values.flatten()
        val passed  = all.count { it.success }
        val failed  = all.size - passed
        println()
        println("  OVERALL: $passed passed, $failed failed, ${all.size} total")
        println()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // JSON results file
    // ─────────────────────────────────────────────────────────────────────────

    fun writeResultsFile() {
        val all = phaseResults.values.flatten()

        val report = TestRunReport(
            timestamp      = Instant.now().toString(),
            overallPassed  = all.count { it.success },
            overallTotal   = all.size,
            phases = phaseResults.entries.associate { (phase, results) ->
                val passed  = results.count { it.success }
                val totalMs = results.sumOf { it.durationMs }
                phase.name to PhaseReport(
                    total          = results.size,
                    passed         = passed,
                    failed         = results.size - passed,
                    totalDurationMs = totalMs,
                    avgDurationMs  = if (results.isNotEmpty()) totalMs / results.size else 0,
                    results        = results.sortedBy { it.index }
                )
            }
        )

        try {
            val file = File(resultsFilePath)
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(report))
            println("Results written to: $resultsFilePath")
        } catch (e: Exception) {
            System.err.println("WARNING: Could not write results file '$resultsFilePath': ${e.message}")
        }
    }
}
