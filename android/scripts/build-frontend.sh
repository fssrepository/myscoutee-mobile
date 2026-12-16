#!/usr/bin/env bash
set -euo pipefail

android_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
frontend_dir="$android_dir/myscoutee-frontend"
bundle_dir="$android_dir/app/src/main/assets/www"

if [[ ! -f "$frontend_dir/package-lock.json" ]]; then
  echo "Frontend source is missing. Run: git submodule update --init --recursive" >&2
  exit 1
fi

cd "$frontend_dir"
npm ci
npm run build:prod

if [[ ! -f "$frontend_dir/prod/index.html" ]]; then
  echo "Frontend build completed without prod/index.html" >&2
  exit 1
fi

if [[ "${1:-}" == "--build-only" ]]; then exit 0; fi

rm -rf "$bundle_dir"
mkdir -p "$bundle_dir"
cp -a "$frontend_dir/prod/." "$bundle_dir/"
