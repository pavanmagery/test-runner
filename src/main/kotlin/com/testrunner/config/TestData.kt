package com.testrunner.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class CardTxn(
    val cardId: String,
    val txnAmt: Double,
    val authRequPtid: String,
    val processorLifeCycleId: String,
    val clearingPtid: String
)

@Serializable
data class TestDataFile(
    val card_txns: List<CardTxn>
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun load(path: String): TestDataFile {
            val file = File(path)
            require(file.exists())  { "Test data file not found: $path" }
            require(file.canRead()) { "Test data file is not readable: $path" }

            val data = try {
                json.decodeFromString<TestDataFile>(file.readText())
            } catch (e: Exception) {
                throw IllegalArgumentException("Failed to parse test data at '$path': ${e.message}", e)
            }

            require(data.card_txns.isNotEmpty()) {
                "Test data file contains an empty 'card_txns' array: $path"
            }

            return data
        }
    }
}
