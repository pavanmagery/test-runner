#!/bin/sh
set -e

DATA_FILE="${TEST_DATA_FILE:-/data/test_data.json}"
CONFIG_FILE="${RUNNER_CONFIG_FILE:-/config/runner_config.json}"

BAR="════════════════════════════════════════════"
echo "$BAR"
echo "  Auth & Clearing Test Runner"
echo "$BAR"
echo ""

# ── Validate test data file (mandatory mount) ─────────────────────────────────

if [ ! -e "$DATA_FILE" ]; then
    echo "ERROR: Test data file not found at: $DATA_FILE"
    echo ""
    echo "Mount your test_data.json when starting the container:"
    echo ""
    echo "  docker run \\"
    echo "    -v /host/path/to/test_data.json:${DATA_FILE}:ro \\"
    echo "    test-runner"
    echo ""
    echo "Or override the path with an environment variable:"
    echo ""
    echo "  docker run \\"
    echo "    -e TEST_DATA_FILE=/data/custom.json \\"
    echo "    -v /host/path/to/custom.json:/data/custom.json:ro \\"
    echo "    test-runner"
    exit 1
fi

if [ ! -r "$DATA_FILE" ]; then
    echo "ERROR: Test data file exists but is not readable: $DATA_FILE"
    echo "Check the file permissions on the bind mount."
    exit 1
fi

# Validate JSON syntax
if ! jq empty "$DATA_FILE" 2>/dev/null; then
    echo "ERROR: Test data file is not valid JSON: $DATA_FILE"
    exit 1
fi

# Validate required key
if ! jq -e '.card_txns' "$DATA_FILE" > /dev/null 2>&1; then
    echo "ERROR: Test data file is missing the required 'card_txns' key: $DATA_FILE"
    exit 1
fi

TXN_COUNT=$(jq '.card_txns | length' "$DATA_FILE")
if [ "$TXN_COUNT" -eq 0 ]; then
    echo "ERROR: 'card_txns' array is empty in: $DATA_FILE"
    exit 1
fi

# ── Validate runner config ────────────────────────────────────────────────────

if [ ! -r "$CONFIG_FILE" ]; then
    echo "ERROR: Runner config not found or not readable: $CONFIG_FILE"
    exit 1
fi

if ! jq empty "$CONFIG_FILE" 2>/dev/null; then
    echo "ERROR: Runner config is not valid JSON: $CONFIG_FILE"
    exit 1
fi

# ── Pre-flight summary ────────────────────────────────────────────────────────

echo "Test data : $DATA_FILE  ($TXN_COUNT transaction(s))"
echo "Config    : $CONFIG_FILE"
echo ""

# ── Hand off to JVM ───────────────────────────────────────────────────────────

exec java -jar /app/test-runner.jar \
    --data   "$DATA_FILE"   \
    --config "$CONFIG_FILE" \
    "$@"
