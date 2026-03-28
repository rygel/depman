#!/usr/bin/env bash
# Runs Renovate in dry-run mode and saves the report to ./output/renovate-report.json

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUTPUT_DIR="$SCRIPT_DIR/output"

# Load .env if it exists
if [[ -f "$SCRIPT_DIR/.env" ]]; then
  set -a
  source "$SCRIPT_DIR/.env"
  set +a
fi

if [[ -z "${RENOVATE_TOKEN:-}" ]]; then
  echo "ERROR: RENOVATE_TOKEN is not set."
  echo "  Copy .env.example to .env and fill in your GitHub token."
  exit 1
fi

mkdir -p "$OUTPUT_DIR"

echo "==> Starting Renovate dry-run scan..."
echo "    Filter: ${RENOVATE_AUTODISCOVER_FILTER:-all repos}"
echo "    Report will be saved to: $OUTPUT_DIR/renovate-report.json"
echo ""

MSYS_NO_PATHCONV=1 docker run --rm \
  -v "$OUTPUT_DIR:/tmp" \
  -v "$SCRIPT_DIR/renovate-config.json:/usr/src/app/config.json:ro" \
  -e RENOVATE_TOKEN="$RENOVATE_TOKEN" \
  -e RENOVATE_CONFIG_FILE="/usr/src/app/config.json" \
  -e RENOVATE_AUTODISCOVER_FILTER="${RENOVATE_AUTODISCOVER_FILTER:-}" \
  renovate/renovate:latest

echo ""
echo "==> Scan complete. Report: $OUTPUT_DIR/renovate-report.json"
echo "    Run ./dashboard.sh to open the DMD dashboard."
