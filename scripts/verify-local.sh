#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
command -v mvn >/dev/null
command -v java >/dev/null
command -v timeout >/dev/null
for port in 2001 3001; do
  if (echo >/dev/tcp/127.0.0.1/"$port") 2>/dev/null; then
    echo "Port $port already occupied; stop the existing service first." >&2
    exit 1
  fi
done
if [[ ! -e client/src/main/resources/Alice_priv.der ]]; then bash scripts/generate-demo-keys.sh; fi
mvn clean install
logs="$(mktemp -d)"
seq_pid= node_pid=
cleanup() {
  if [[ -n "$node_pid" ]]; then kill "$node_pid" 2>/dev/null || true; fi
  if [[ -n "$seq_pid" ]]; then kill "$seq_pid" 2>/dev/null || true; fi
}
trap cleanup EXIT
wait_port() {
  for i in {1..60}; do
    if (echo >/dev/tcp/127.0.0.1/"$1") 2>/dev/null; then return; fi
    sleep 1
  done
  echo "Service failed to start. Logs: $logs" >&2
  return 1
}
(cd sequencer && exec mvn exec:java -Dexec.args="3001 4 5") >"$logs/sequencer.log" 2>&1 &
seq_pid=$!
wait_port 3001
(cd node && exec mvn exec:java -Dexec.args="2001 OrgA localhost:3001") >"$logs/node.log" 2>&1 &
node_pid=$!
wait_port 2001
set +e
timeout 600 bash tests/run_tests.sh 2>&1 | tee "$logs/tests.log"
result=${PIPESTATUS[0]}
set -e
echo "Test runner exit: $result"
passed="$(grep -c 'TEST PASSED' "$logs/tests.log" || true)"
failed="$(grep -c 'TEST FAILED' "$logs/tests.log" || true)"
echo "Passed: $passed"
echo "Failed: $failed"
echo "Logs: $logs"
if [[ "$result" != 0 || "$failed" != 0 || "$passed" != 20 ]]; then exit 1; fi
