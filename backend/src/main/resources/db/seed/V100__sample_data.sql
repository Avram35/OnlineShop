-- Probni podaci SAMO za razvoj (spring.flyway.locations u dev profilu).
-- Prodavnica: 19 proizvoda (18 aktivnih), 9 kategorija, 21 karakteristika.
-- Korisnike ne ubacujemo ovde: admin nalog pravi aplikacija pri prvom pokretanju,


INSERT INTO Category (Id, Name, ParentId) VALUES
    (1, 'Telefoni', NULL),
    (2, 'Laptopovi', NULL),
    (3, 'Televizori', NULL),
    (4, 'Audio', NULL),
    (5, 'Oprema', NULL),
    (6, 'Slušalice', 4),
    (7, 'Zvučnici', 4),
    (8, 'Miševi i tastature', 5),
    (9, 'Punjači i kablovi', 5);

INSERT INTO Product (Id, CategoryId, Name, Description, Price, VatRate, ImageUrl, Active) VALUES
    ( 1, 1, 'Samsung Galaxy A55 128 GB',   'Telefon sa AMOLED ekranom i trostrukom kamerom.',  44990.00, 20.00, NULL, TRUE),
    ( 2, 1, 'Samsung Galaxy A55 256 GB',   'Isti model, više memorije.',                        49990.00, 20.00, NULL, TRUE),
    ( 3, 1, 'iPhone 15 128 GB',            'Apple telefon sa USB-C priključkom.',              104990.00, 20.00, NULL, TRUE),
    ( 4, 1, 'iPhone 15 256 GB',            'Isti model, više memorije.',                       119990.00, 20.00, NULL, TRUE),
    ( 5, 1, 'Xiaomi Redmi Note 13 256 GB', 'Povoljan telefon sa velikom baterijom.',            27990.00, 20.00, NULL, TRUE),
    ( 6, 2, 'Lenovo IdeaPad Slim 3 15',    'Lagan laptop za školu i posao.',                    69990.00, 20.00, NULL, TRUE),
    ( 7, 2, 'ASUS Vivobook 14',            'Kompaktan laptop od 14 inča.',                      59990.00, 20.00, NULL, TRUE),
    ( 8, 2, 'Dell Inspiron 15',            'Laptop sa velikim diskom.',                         84990.00, 20.00, NULL, TRUE),
    ( 9, 2, 'MacBook Air 13 M3',           'Tih laptop bez ventilatora.',                      159990.00, 20.00, NULL, TRUE),
    (10, 3, 'Samsung 43" Crystal UHD',     '4K televizor za manju sobu.',                       39990.00, 20.00, NULL, TRUE),
    (11, 3, 'LG 55" 4K UHD',               '4K televizor sa webOS sistemom.',                   59990.00, 20.00, NULL, TRUE),
    (12, 3, 'Sony 65" Bravia 4K',          'Veliki 4K televizor.',                             129990.00, 20.00, NULL, TRUE),
    (13, 6, 'Sony WH-1000XM5',             'Bežične slušalice sa poništavanjem buke.',          44990.00, 20.00, NULL, TRUE),
    (14, 6, 'JBL Tune 520BT',              'Lagane bežične slušalice.',                          5990.00, 20.00, NULL, TRUE),
    (15, 7, 'JBL Flip 6',                  'Prenosivi zvučnik otporan na vodu.',                14990.00, 20.00, NULL, TRUE),
    (16, 8, 'Logitech MX Master 3S',       'Bežični miš za rad.',                               13990.00, 20.00, NULL, TRUE),
    (17, 8, 'Logitech K120',               'Žična tastatura.',                                   1490.00, 20.00, NULL, TRUE),
    (18, 9, 'Anker punjač 65 W USB-C',     'Brzi punjač za telefon i laptop.',                   5490.00, 20.00, NULL, TRUE),
    (19, 9, 'USB-C kabl 2 m',              'Više se ne prodaje (KAT-06).',                        990.00, 20.00, NULL, FALSE);

INSERT INTO Attribute (Id, Name, Value) VALUES
    ( 1, 'Boja', 'Crna'),
    ( 2, 'Boja', 'Bela'),
    ( 3, 'Boja', 'Plava'),
    ( 4, 'Boja', 'Srebrna'),
    ( 5, 'RAM', '8 GB'),
    ( 6, 'RAM', '16 GB'),
    ( 7, 'RAM', '32 GB'),
    ( 8, 'Memorija', '128 GB'),
    ( 9, 'Memorija', '256 GB'),
    (10, 'Memorija', '512 GB'),
    (11, 'Memorija', '1 TB'),
    (12, 'Dijagonala', '6,1"'),
    (13, 'Dijagonala', '6,7"'),
    (14, 'Dijagonala', '14"'),
    (15, 'Dijagonala', '15,6"'),
    (16, 'Dijagonala', '43"'),
    (17, 'Dijagonala', '55"'),
    (18, 'Dijagonala', '65"'),
    (19, 'Povezivanje', 'Bluetooth'),
    (20, 'Povezivanje', 'USB-C'),
    (21, 'Povezivanje', 'Žično');

INSERT INTO ProductAttribute (ProductId, AttributeId) VALUES
    ( 1, 1), ( 1, 5), ( 1, 8), ( 1, 13),
    ( 2, 3), ( 2, 5), ( 2, 9), ( 2, 13),
    ( 3, 1), ( 3, 8), ( 3, 12),
    ( 4, 2), ( 4, 9), ( 4, 12),
    ( 5, 1), ( 5, 5), ( 5, 9), ( 5, 13),
    ( 6, 4), ( 6, 6), ( 6, 10), ( 6, 15),
    ( 7, 4), ( 7, 5), ( 7, 10), ( 7, 14),
    ( 8, 1), ( 8, 6), ( 8, 11), ( 8, 15),
    ( 9, 4), ( 9, 6), ( 9, 9),
    (10, 1), (10, 16),
    (11, 1), (11, 17),
    (12, 1), (12, 18),
    (13, 1), (13, 19),
    (14, 3), (14, 19),
    (15, 1), (15, 19),
    (16, 1), (16, 19),
    (17, 1), (17, 21),
    (18, 2), (18, 20),
    (19, 2), (19, 20);

INSERT INTO Stock (ProductId, Quantity, Reserved) VALUES
    ( 1, 12, 0), ( 2, 3, 0), ( 3, 6, 0), ( 4, 2, 0), ( 5, 20, 0),
    ( 6, 8, 0), ( 7, 5, 0), ( 8, 4, 0), ( 9, 3, 0),
    (10, 7, 0), (11, 5, 0), (12, 0, 0),             -- Sony 65" nema na stanju
    (13, 9, 0), (14, 25, 0), (15, 11, 0),
    (16, 14, 0), (17, 40, 0), (18, 30, 0), (19, 0, 0);
