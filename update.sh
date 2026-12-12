#!/bin/sh
set -eu
cd "$(dirname "$0")"

if [ "$(git branch --show-current)" != main ]; then
    echo "main ブランチで実行してください。" >&2
    exit 1
fi

git add --all
if ! git diff --cached --quiet; then
    git commit -m "${1:-Update Plotter}"
fi
git push -u origin main
