#!/usr/bin/env bash
# Rezervna kopija baze i slika proizvoda, iz korena projekta:
#   bash deploy/backup-db.sh
# Pravi backups/onlineshop-<datum>.sql.gz i backups/uploads-<datum>.tar.gz i cuva poslednjih 7 od svakog.
# Pokreni pre svakog azuriranja (git pull + docker compose up).
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p backups
STAMP=$(date +%Y-%m-%d-%H%M)

# lozinka se ne kuca i ne vidi se u listi procesa: koristi se promenljiva iz samog kontejnera baze
docker compose exec -T db sh -c 'exec mariadb-dump -uroot -p"$MARIADB_ROOT_PASSWORD" --single-transaction --routines onlineshop' \
    | gzip > "backups/onlineshop-$STAMP.sql.gz"
docker compose exec -T backend tar -C /app -czf - uploads > "backups/uploads-$STAMP.tar.gz"

ls -1t backups/onlineshop-*.sql.gz | tail -n +8 | xargs -r rm --
ls -1t backups/uploads-*.tar.gz | tail -n +8 | xargs -r rm --
echo "Sacuvano: backups/onlineshop-$STAMP.sql.gz, backups/uploads-$STAMP.tar.gz"
