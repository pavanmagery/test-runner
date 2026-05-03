# Auth & Clearing Test Runner

A Kotlin-based test runner for executing authorization request and clearing advice curl commands against a set of card transactions. Supports sequential and concurrent execution modes per phase, configurable concurrency, and Docker-first deployment with a mountable test data file.

---

## Project Structure

```
test-runner/
├── src/main/kotlin/com/testrunner/
│   ├── Main.kt                          Entry point, CLI arg parsing
│   ├── config/
│   │   ├── RunnerConfig.kt              Runtime configuration model
│   │   └── TestData.kt                  Card transaction data model
│   ├── model/
│   │   ├── Phase.kt                     AUTH / CLEARING enum
│   │   └── RequestResult.kt             Per-request outcome
│   ├── template/
│   │   └── CurlTemplateEngine.kt        Placeholder substitution
│   ├── runner/
│   │   ├── TestRunner.kt                Two-phase orchestrator
│   │   ├── PhaseExecutor.kt             Sequential / concurrent dispatcher
│   │   └── RequestExecutor.kt           ProcessBuilder → curl
│   └── reporting/
│       ├── TestRunReport.kt             Serializable report model
│       └── ResultCollector.kt           Console table + JSON file output
├── config/
│   ├── runner_config.json               Baked into image (no test data here)
│   ├── auth_request.curl                Auth curl template (baked in, overridable)
│   └── clearing_advice.curl             Clearing curl template (baked in, overridable)
├── docker/
│   └── entrypoint.sh                    Pre-flight validation before JVM launch
├── data/
│   └── test_data_sample.json            Reference only — NOT copied into image
├── Dockerfile
└── build.gradle.kts
```

---

## Curl Templates

Edit `config/auth_request.curl` and `config/clearing_advice.curl`.  
The following placeholders are substituted per transaction:

| Placeholder              | Source field             |
|--------------------------|--------------------------|
| `{cardId}`               | `card_txns[i].cardId`            |
| `{txnAmt}`               | `card_txns[i].txnAmt`            |
| `{authRequPtid}`         | `card_txns[i].authRequPtid`      |
| `{processorLifeCycleId}` | `card_txns[i].processorLifeCycleId` |
| `{clearingPtid}`         | `card_txns[i].clearingPtid`      |

Add `-w "\n%{http_code}"` to your curl command to have the HTTP status code
displayed in the summary table and included in the JSON results.

---

## Test Data File

Create your `test_data.json` following this structure (see `data/test_data_sample.json`):

```json
{
  "card_txns": [
    {
      "cardId": "CARD-001",
      "txnAmt": 0.25,
      "authRequPtid": "AUTH-PTID-001",
      "processorLifeCycleId": "LIFECYCLE-001",
      "clearingPtid": "CLR-PTID-001"
    }
  ]
}
```

This file is **never baked into the Docker image**. It must be mounted at runtime.

---

## Runner Configuration (`runner_config.json`)

| Field                  | Type                       | Default                         | Description                                 |
|------------------------|----------------------------|---------------------------------|---------------------------------------------|
| `authMode`             | `SEQUENTIAL` / `CONCURRENT`| `SEQUENTIAL`                    | Execution mode for auth phase               |
| `clearingMode`         | `SEQUENTIAL` / `CONCURRENT`| `SEQUENTIAL`                    | Execution mode for clearing phase           |
| `concurrentSeats`      | int                        | `4`                             | Max parallel workers when mode is CONCURRENT|
| `authCurlTemplateFile` | string (path)              | `/config/auth_request.curl`     | Path to auth curl template                  |
| `clearingCurlTemplateFile` | string (path)          | `/config/clearing_advice.curl`  | Path to clearing curl template              |
| `timeoutSeconds`       | int                        | `30`                            | Per-request timeout                         |
| `resultsFile`          | string (path)              | `/results/test_results.json`    | Where to write the JSON results             |

---

## Building

```bash
# Fat JAR
./gradlew shadowJar

# Docker image
docker build -t test-runner .
```

---

## Running

### Minimal (bind mount test data)
```bash
docker run \
  -v /path/to/test_data.json:/data/test_data.json:ro \
  test-runner
```

### Save results back to host
```bash
docker run \
  -v /path/to/test_data.json:/data/test_data.json:ro \
  -v /path/to/results:/results \
  test-runner
```

### Override runner config
```bash
docker run \
  -v /path/to/test_data.json:/data/test_data.json:ro \
  -v /path/to/runner_config.json:/config/runner_config.json:ro \
  test-runner
```

### Override mode and seats via CLI (passed through entrypoint to the JAR)
```bash
docker run \
  -v /path/to/test_data.json:/data/test_data.json:ro \
  test-runner --auth-mode PAR --clear-mode PAR --seats 8
```

### Run locally (outside Docker)
```bash
java -jar build/libs/test-runner.jar \
  --data   data/test_data_sample.json \
  --config config/runner_config.json
```

---

## Path Resolution Priority

Both the data file and config file paths are resolved in this order:

```
1. CLI argument   --data / --config
2. Env variable   TEST_DATA_FILE / RUNNER_CONFIG_FILE
3. Docker default /data/test_data.json / /config/runner_config.json
```

---

## Output

### Console
```
Phase 1: Authorization [SEQUENTIAL]
  [1/3] Sending for card: CARD-001
         OK   | 142ms | HTTP 200
  [2/3] Sending for card: CARD-002
         OK   | 138ms | HTTP 200

Phase 2: Clearing [CONCURRENT | seats=4]
  [1/3] Sending for card: CARD-001 [DefaultDispatcher-worker-1]
  [2/3] Sending for card: CARD-002 [DefaultDispatcher-worker-2]
         OK   | 95ms | HTTP 200
         OK   | 101ms | HTTP 200

TEST RUN SUMMARY
  AUTH PHASE
  Passed: 3  Failed: 0  Total: 3  |  Avg: 140ms  Total time: 420ms
  ...
```

### JSON results file (`/results/test_results.json`)
```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "overallPassed": 6,
  "overallTotal": 6,
  "phases": {
    "AUTH": { "total": 3, "passed": 3, "failed": 0, ... },
    "CLEARING": { "total": 3, "passed": 3, "failed": 0, ... }
  }
}
```
