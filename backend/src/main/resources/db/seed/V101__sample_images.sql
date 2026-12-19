-- Probne slike (samo dev profil, kao V100). Fajlove kopira SeedImagesInstaller iz resources/seed-images.
-- Samo proizvodi bez slike: slika koju je admin vec postavio ostaje.
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000001.webp' WHERE Id = 1 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000002.webp' WHERE Id = 2 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000003.webp' WHERE Id = 3 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000004.webp' WHERE Id = 4 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000005.webp' WHERE Id = 5 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000006.webp' WHERE Id = 6 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000007.webp' WHERE Id = 7 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000008.webp' WHERE Id = 8 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000009.webp' WHERE Id = 9 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000010.webp' WHERE Id = 10 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000011.webp' WHERE Id = 11 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000012.webp' WHERE Id = 12 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000013.webp' WHERE Id = 13 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000014.webp' WHERE Id = 14 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000015.webp' WHERE Id = 15 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000016.webp' WHERE Id = 16 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000017.webp' WHERE Id = 17 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000018.webp' WHERE Id = 18 AND ImageUrl IS NULL;
UPDATE Product SET ImageUrl = '/api/catalog/images/00000000-0000-0000-0000-000000000019.webp' WHERE Id = 19 AND ImageUrl IS NULL;
