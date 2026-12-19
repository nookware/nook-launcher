#!/usr/bin/env bash
# Merge an upstream mLauncher release into a sync branch, then build it.
# Usage: nook/sync.sh [tag]      (default: newest x.y.z.w release tag)
#
# On success you're left on sync/<tag>: install it, try it, then
#   git switch main && git merge --ff-only sync/<tag> && git push
set -euo pipefail
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"

[ -z "$(git status --porcelain)" ] || { echo "working tree not clean" >&2; exit 1; }

git fetch -q upstream --tags
tag=${1:-$(git tag -l '[0-9]*.[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | head -1)}
current=$(git merge-base main upstream/main)

if git merge-base --is-ancestor "$tag" main; then echo "upstream $tag is already merged"; exit 0; fi
echo "upstream $(git describe --tags --match '[0-9]*.[0-9]*.[0-9]*.[0-9]*' "$current") -> $tag"
git log --oneline "$current..$tag" | wc -l | xargs echo "upstream commits:"

git switch -q -c "sync/$tag" main
if ! git merge -q --no-ff -m "Merge upstream mLauncher $tag" "$tag"; then
  echo; echo "CONFLICTS (resolve, commit, then rerun nook/build.sh):"
  git diff --name-only --diff-filter=U
  exit 1
fi

# New upstream version -> nook revision starts over (versionCode stays monotonic).
echo 1 > nook/REV
git commit -q -m "nook: rev 1 on upstream $tag" nook/REV

nook/build.sh debug
nook/footprint.sh
