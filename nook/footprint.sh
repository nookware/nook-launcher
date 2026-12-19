#!/usr/bin/env bash
# How much of upstream's code does nook touch?  Lists every upstream-owned file that
# differs from the upstream commit we last merged (merge-base with upstream/main). Keep this list short: every
# line here is a possible merge conflict. Usage: nook/footprint.sh [--diff]
set -euo pipefail
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"

base=$(git merge-base HEAD upstream/main)

# Paths nook owns outright (never conflict). Keep in sync with NOOK.md.
own=(':!nook' ':!NOOK.md' ':!app/nook.gradle' ':!app/src/nook' ':!.github/workflows/nook-*' ':!themes/nook-*')

echo "upstream base: $(git describe --tags --match '[0-9]*.[0-9]*.[0-9]*.[0-9]*' "$base" 2>/dev/null || echo "$base")"
if [ "${1:-}" = "--diff" ]; then
  git diff "$base" HEAD -- . "${own[@]}"
else
  git diff --stat "$base" HEAD -- . "${own[@]}"
fi
