#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
profile="${1:-prod}"
python3 Scripts/configure.py "$profile"
if [[ "${2:-}" != --reuse-frontend ]]; then
    bash ../android/scripts/build-frontend.sh --build-only
fi
node Scripts/bundle.cjs
