#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Usage: tools/publish_web.sh [LINE]   Builds and tests the web app and puts exactly these files online (GitHub Pages, branch gh-pages).
# LINE is added to the message of the commit there.
set -euo pipefail
cd "$(dirname "$0")/.."

# What is online can then always be built again from this commit.
[ -z "$(git status --porcelain)" ] || { echo "there are changes that are not committed" >&2; exit 1; }
version=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
source=$(git rev-parse --short HEAD)

tools/build.sh web

git fetch -q origin
parent=$(git rev-parse -q --verify origin/gh-pages || true)
# An index of its own: the working folder and the current branch stay as they are.
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
export GIT_DIR="$PWD/.git" GIT_INDEX_FILE="$temp/index"
git --work-tree="$PWD/web/build/site" -C web/build/site add --all --force .
# Without this file GitHub would first send the pages through Jekyll.
git update-index --add --cacheinfo "100644,$(git hash-object -w --stdin </dev/null),.nojekyll"
tree=$(git write-tree)
if [ -n "$parent" ] && [ "$tree" = "$(git rev-parse "$parent^{tree}")" ]; then echo "already online"; exit 0; fi
commit=$(git commit-tree "$tree" ${parent:+-p "$parent"} -m "Web app $version from $source" ${1:+-m "$1"})
git push -q origin "$commit:refs/heads/gh-pages"
echo "pushed $commit, online in a few minutes: https://alexschmitz222.github.io/detective-clues/"
