#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

exec 9>/tmp/onlineshop-deploy.lock
flock -n 9 || exit 0

git fetch -q origin main
if git merge-base --is-ancestor origin/main HEAD; then
    exit 0
fi
if ! git merge-base --is-ancestor HEAD origin/main; then
    echo "== $(date '+%Y-%m-%d %H:%M:%S') main nije nastavak verzije na serveru, deploy preskocen"
    exit 1
fi

echo "== $(date '+%Y-%m-%d %H:%M:%S') novi commit: $(git log -1 --format='%h %s' origin/main)"
bash deploy/backup-db.sh
git merge --ff-only origin/main
docker compose up -d --build
docker image prune -f
echo "== $(date '+%Y-%m-%d %H:%M:%S') deploy zavrsen"
