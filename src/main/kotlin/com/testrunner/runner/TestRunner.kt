package com.testrunner.runner

import com.testrunner.config.CardTxn
import com.testrunner.config.RunnerConfig
import com.testrunner.model.Phase
import com.testrunner.reporting.ResultCollector
import com.testrunner.template.CurlTemplateEngine
import java.io.File

/**
 * Orchestrates the two-phase test run.
 *
 * Phase 1 (AUTH) always completes fully before Phase 2 (CLEARING) starts.
 * The execution mode of each phase is independent (e.g. AUTH=SEQ, CLEARING=PAR).
 */
class TestRunner(private val config: RunnerConfig) {

    private val templateEngine  = CurlTemplateEngine()
    private val requestExecutor = RequestExecutor(config.timeoutSeconds)
    private val phaseExecutor   = PhaseExecutor(templateEngine, requestExecutor)
    private val resultCollector = ResultCollector(config.resultsFile)

    suspend fun run(cardTxns: List<CardTxn>) {
        val authTemplate     = loadTemplate(config.authCurlTemplateFile,     "auth")
        val clearingTemplate = loadTemplate(config.clearingCurlTemplateFile, "clearing")

        // ── Phase 1: Authorization ────────────────────────────────────────────
        printPhaseHeader(1, "Authorization", config.authMode.name, config.concurrentSeats)

        val authResults = phaseExecutor.execute(
            phase    = Phase.AUTH,
            cardTxns = cardTxns,
            template = authTemplate,
            mode     = config.authMode,
            seats    = config.concurrentSeats
        )
        resultCollector.addPhaseResults(Phase.AUTH, authResults)

        // ── Hard barrier: clearing never starts until all auth results are in ─
        println()

        // ── Phase 2: Clearing ─────────────────────────────────────────────────
        printPhaseHeader(2, "Clearing", config.clearingMode.name, config.concurrentSeats)

        val clearingResults = phaseExecutor.execute(
            phase    = Phase.CLEARING,
            cardTxns = cardTxns,
            template = clearingTemplate,
            mode     = config.clearingMode,
            seats    = config.concurrentSeats
        )
        resultCollector.addPhaseResults(Phase.CLEARING, clearingResults)

        // ── Report ────────────────────────────────────────────────────────────
        println()
        resultCollector.printSummary()
        resultCollector.writeResultsFile()
    }

    private fun loadTemplate(path: String, label: String): String {
        val file = File(path)
        require(file.exists())  { "$label curl template not found: $path" }
        require(file.canRead()) { "$label curl template is not readable: $path" }
        return file.readText().trim()
    }

    private fun printPhaseHeader(num: Int, name: String, mode: String, seats: Int) {
        val seatsInfo = if (mode == "CONCURRENT") " | seats=$seats" else ""
        val bar = "═".repeat(54)
        println("╔$bar╗")
        println("║  Phase $num: $name [$mode$seatsInfo]".padEnd(55) + "║")
        println("╚$bar╝")
    }
}
