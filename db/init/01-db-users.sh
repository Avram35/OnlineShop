#!/bin/bash
# Pokrece ga MariaDB kontejner samo pri prvom podizanju (prazan volume dbdata).
# Dva korisnika baze, sa lozinkama iz .env (iste koje koristi backend):
#   migracije (sme da menja strukturu) i aplikacija (samo podaci, bez DROP i ALTER).
set -eo pipefail   # bez -u: kad fajl nije izvrsni, MariaDB ga ucita u svoju skriptu

# ' i \ u lozinki ne smeju da prekinu SQL
sql_quote() { local v=${1//\/\\}; printf "'%s'" "${v//\'/\'\'}"; }

mariadb --protocol=socket -uroot -p"${MARIADB_ROOT_PASSWORD}" <<SQL
CREATE USER IF NOT EXISTS $(sql_quote "$DB_MIGRATION_USER")@'%' IDENTIFIED BY $(sql_quote "$DB_MIGRATION_PASSWORD");
GRANT ALL PRIVILEGES ON onlineshop.* TO $(sql_quote "$DB_MIGRATION_USER")@'%';

CREATE USER IF NOT EXISTS $(sql_quote "$DB_APP_USER")@'%' IDENTIFIED BY $(sql_quote "$DB_APP_PASSWORD");
GRANT SELECT, INSERT, UPDATE, DELETE ON onlineshop.* TO $(sql_quote "$DB_APP_USER")@'%';

FLUSH PRIVILEGES;
SQL
