-- Pokrece ga MariaDB kontejner samo pri prvom podizanju (docker-entrypoint-initdb.d).
-- Dva korisnika baze: jedan za migracije (sme da menja strukturu), jedan za aplikaciju (ne sme).
-- Lozinke su ovde primeri; prave idu u .env i NE stavljaju se u repozitorijum.

CREATE USER IF NOT EXISTS 'shop_migrator'@'%' IDENTIFIED BY 'change_me_migrator';
GRANT ALL PRIVILEGES ON onlineshop.* TO 'shop_migrator'@'%';

CREATE USER IF NOT EXISTS 'shop_app'@'%' IDENTIFIED BY 'change_me_app';
GRANT SELECT, INSERT, UPDATE, DELETE ON onlineshop.* TO 'shop_app'@'%';   -- bez DROP i ALTER

FLUSH PRIVILEGES;
