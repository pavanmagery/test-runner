package com.testrunner.runner

import com.testrunner.config.CardTxn
import com.testrunner.config.ExecutionMode
import com.testrunner.model.Phase
import com.testrunner.model.RequestResult
import com.testrunner.template.CurlTemplateEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Executes all transactions for a single phase (AUTH or CLEARING).
 *
 * - SEQUENTIAL: transactions run one at a time, in list order.
 * - CONCURRENT: transactions run in parallel, capped at [seats] simultaneous workers.
 *               Results are returned in the original index order regardless of
 *               completion order.
 */
class PhaseExecutor(
    private val templateEngine: CurlTemplateEngine,
    private val requestExecutor: RequestExecutor
) {

    suspend fun execute(
        phase: Phase,
        cardTxns: List<CardTxn>,
        template: String,
        mode: ExecutionMode,
        seats: Int
    ): List<RequestResult> = when (mode) {
        ExecutionMode.SEQUENTIAL -> executeSequentially(phase, cardTxns, template)
        ExecutionMode.CONCURRENT -> executeConcurrently(phase, cardTxns, template, seats)
    }

    // -------------------------------------------------------------------------
    // Sequential
    // -------------------------------------------------------------------------

    private suspend fun executeSequentially(
        phase: Phase,
        cardTxns: List<CardTxn>,
        template: String
    ): List<RequestResult> = cardTxns.mapIndexed { index, txn ->
        val cmd = resolveAndValidate(template, txn)
        logStart(index, cardTxns.size, txn.cardId)
        val result = withContext(Dispatchers.IO) {
            requestExecutor.execute(index, phase, txn.cardId, cmd)
        }
        logEnd(result)
        result
    }

    // -------------------------------------------------------------------------
    // Concurrent
    // -------------------------------------------------------------------------

    private suspend fun executeConcurrently(
        phase: Phase,
        cardTxns: List<CardTxn>,
        template: String,
        seats: Int
    ): List<RequestResult> {
        val semaphore = Semaphore(seats)
        return coroutineScope {
            cardTxns.mapIndexed { index, txn ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val cmd = resolveAndValidate(template, txn)
                        logStart(index, cardTxns.size, txn.cardId, concurrent = true)
                        val result = requestExecutor.execute(index, phase, txn.cardId, cmd)
                        logEnd(result)
                        result
                    }
                }
            }.awaitAll()  // preserves original index order
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun resolveAndValidate(template: String, txn: CardTxn): String {
        val resolved = templateEngine.resolve(template, txn)
        println("Resolved template:$resolved")
        val unresolved = templateEngine.findUnresolvedPlaceholders(resolved)
        if (unresolved.isNotEmpty()) {
            println("  WARNING: Unresolved placeholders in template: $unresolved")
        }
        return resolved
    }

    private fun logStart(index: Int, total: Int, cardId: String, concurrent: Boolean = false) {
        val threadInfo = if (concurrent) " [${Thread.currentThread().name}]" else ""
        println("  [${index + 1}/$total] Sending for card: $cardId$threadInfo")
    }

    private fun logEnd(result: RequestResult) {
        val status = if (result.success) "OK  " else "FAIL"
        val http   = result.httpStatus?.let { " | HTTP $it" } ?: ""
        val err    = if (!result.success && result.error != null) " | ${result.error}" else ""
        println("         $status | ${result.durationMs}ms$http$err")
    }
}
