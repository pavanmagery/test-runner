package com.testrunner

import com.testrunner.config.RunnerConfig
import com.testrunner.config.TestDataFile
import com.testrunner.runner.TestRunner
import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val cliArgs = parseArgs(args)

    if ("--help" in args || "-h" in args) {
        printUsage()
        exitProcess(0)
    }

    // Path resolution: CLI arg > env var > Docker default
    val configPath = cliArgs["--config"]
        ?: System.getenv("RUNNER_CONFIG_FILE")
        ?: "/config/runner_config.json"

    val dataPath = cliArgs["--data"]
        ?: System.getenv("TEST_DATA_FILE")
        ?: "/data/test_data.json"

    println("Loading config   : $configPath")
    println("Loading test data: $dataPath")
    println()

    val config = try {
        RunnerConfig.load(configPath).applyOverrides(cliArgs)
    } catch (e: Exception) {
        System.err.println("ERROR: Failed to load runner config — ${e.message}")
        exitProcess(1)
    }

    val testData = try {
        TestDataFile.load(dataPath)
    } catch (e: Exception) {
        System.err.println("ERROR: Failed to load test data — ${e.message}")
        exitProcess(1)
    }

    println("Transaction count : ${testData.card_txns.size}")
    println("Auth mode         : ${config.authMode}")
    println("Clearing mode     : ${config.clearingMode}")
    println("Concurrent seats  : ${config.concurrentSeats}")
    println("Request timeout   : ${config.timeoutSeconds}s")
    println()

    val runner = TestRunner(config)
    runBlocking { runner.run(testData.card_txns) }
}

/**
 * Parses "--key value" pairs from the args array into a map.
 * Flags without a value (e.g. "--help") are stored with an empty string value.
 */
private fun parseArgs(args: Array<String>): Map<String, String> {
    val map = mutableMapOf<String, String>()
    var i = 0
    while (i < args.size) {
        val arg = args[i]
        if (arg.startsWith("--")) {
            val nextIsValue = i + 1 < args.size && !args[i + 1].startsWith("--")
            if (nextIsValue) {
                map[arg] = args[i + 1]
                i += 2
            } else {
                map[arg] = ""
                i++
            }
        } else {
            i++
        }
    }
    return map
}

private fun printUsage() {
    println("""
        Usage: test-runner [options]

        Options:
          --data   <path>     Path to test_data.json  (default: /data/test_data.json)
          --config <path>     Path to runner_config.json (default: /config/runner_config.json)
          --auth-mode  <mode> Override auth execution mode:    SEQ | PAR
          --clear-mode <mode> Override clearing execution mode: SEQ | PAR
          --seats  <n>        Override number of concurrent seats (integer)
          --help              Show this message

        Environment variables (lower priority than CLI args):
          TEST_DATA_FILE      Equivalent to --data
          RUNNER_CONFIG_FILE  Equivalent to --config
    """.trimIndent())
}
