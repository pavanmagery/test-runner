package com.testrunner.template

import com.testrunner.config.CardTxn

/**
 * Resolves a curl command template by substituting all known placeholders
 * with values from a [CardTxn].
 *
 * Supported placeholders (case-sensitive):
 *   {cardId}, {txnAmt}, {authRequPtid}, {processorLifeCycleId}, {clearingPtid}
 */
class CurlTemplateEngine {

    fun resolve(template: String, txn: CardTxn): String {
        return template
            .replace("{cardId}",               txn.cardId)
            .replace("{txnAmt}",               txn.txnAmt.toString())
            .replace("{authRequPtid}",          txn.authRequPtid)
            .replace("{processorLifeCycleId}",  txn.processorLifeCycleId)
            .replace("{clearingPtid}",          txn.clearingPtid)
    }

    /**
     * Returns all placeholder tokens still present in the resolved command.
     * Useful for validation: if any remain, the template has an unknown placeholder.
     */
    fun findUnresolvedPlaceholders(resolved: String): List<String> {
        val pattern = Regex("\\{[^}]+\\}")
        return pattern.findAll(resolved).map { it.value }.toList()
    }
}
