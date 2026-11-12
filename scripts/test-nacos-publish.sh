#!/usr/bin/env bash
# Execute the real publisher against a fake curl; never makes HTTP requests.
set -euo pipefail
repo=$(cd "$(dirname "$0")/.." && pwd)
publisher="$repo/server/nacos/publish.sh"
output=$(mktemp)
trap 'rm -f "$output"' EXIT
curl() {
  local arg id=''
  for arg in "$@"; do
    case "$arg" in
      */auth/login) echo '{"accessToken":"test-only"}'; return ;;
      dataId=*) id=${arg#dataId=} ;;
    esac
  done
  printf '%s\n' "$id" >> "$output"
  if [ "${fail_publish:-false}" = true ]; then echo false; else echo true; fi
}
export -f curl
export output
export NACOS_ADDR=127.0.0.1:8848 NACOS_NAMESPACE=survey-dev NACOS_PASSWORD=test-only
bash "$publisher" dev > /dev/null
for id in survey-gateway-sentinel-flow survey-gateway-sentinel-degrade survey-sentinel-flow.json survey-sentinel-degrade.json; do
  grep -Fxq "$id" "$output" || { echo "Missing ID: $id"; exit 1; }
done
: > "$output"
export NACOS_NAMESPACE=production-id
if bash "$publisher" dev >/dev/null 2>&1; then echo 'Dev guard failed'; exit 1; fi
[ ! -s "$output" ] || { echo 'Guard made a publish call'; exit 1; }
export NACOS_NAMESPACE=survey-dev
export fail_publish=true
if bash "$publisher" dev >/dev/null 2>&1; then echo 'Publish failure ignored'; exit 1; fi
[ "$(wc -l < "$output")" -eq 1 ] || { echo 'Continued after failure'; exit 1; }
echo 'PASS: Bash publisher IDs, dev isolation, fail-fast'
