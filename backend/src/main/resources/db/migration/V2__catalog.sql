-- V2: katalog (MVP)

CREATE TABLE Category (
    Id        INT          NOT NULL AUTO_INCREMENT,
    Name      VARCHAR(100) NOT NULL,
    ParentId  INT          NULL,                     -- prazno = prva kategorija
    PRIMARY KEY (Id),
    CONSTRAINT FK_Category_Parent FOREIGN KEY (ParentId) REFERENCES Category (Id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE Product (
    Id           BIGINT        NOT NULL AUTO_INCREMENT,
    CategoryId   INT           NOT NULL,
    Name         VARCHAR(200)  NOT NULL,
    Description  TEXT          NULL,
    Price        DECIMAL(12,2) NOT NULL,             -- sa PDV-om
    VatRate      DECIMAL(5,2)  NOT NULL DEFAULT 20.00,
    ImageUrl     VARCHAR(500)  NULL,
    Active       BOOLEAN       NOT NULL DEFAULT TRUE, -- KAT-06: ne brise se, deaktivira se
    PRIMARY KEY (Id),
    CONSTRAINT FK_Product_Category FOREIGN KEY (CategoryId) REFERENCES Category (Id),
    CONSTRAINT CK_Product_Price CHECK (Price >= 0),
    CONSTRAINT CK_Product_VatRate CHECK (VatRate BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- katalog se uvek lista stranicu po stranicu (LIMIT/OFFSET) i sortira po nazivu ili ceni
CREATE INDEX IX_Product_Name ON Product (Name);      -- KAT-04: pretraga i sortiranje po nazivu
CREATE INDEX IX_Product_Price ON Product (Price);    -- sortiranje i filter po ceni

CREATE TABLE Attribute (
    Id     INT          NOT NULL AUTO_INCREMENT,
    Name   VARCHAR(60)  NOT NULL,                    -- npr 'RAM'
    Value  VARCHAR(100) NOT NULL,                    -- npr '16 GB'
    PRIMARY KEY (Id),
    CONSTRAINT UK_Attribute_Name_Value UNIQUE (Name, Value)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE ProductAttribute (
    Id           BIGINT NOT NULL AUTO_INCREMENT,
    ProductId    BIGINT NOT NULL,
    AttributeId  INT    NOT NULL,
    PRIMARY KEY (Id),
    CONSTRAINT UK_ProductAttribute_ProductId_AttributeId UNIQUE (ProductId, AttributeId),
    CONSTRAINT FK_ProductAttribute_Product FOREIGN KEY (ProductId) REFERENCES Product (Id) ON DELETE CASCADE,
    CONSTRAINT FK_ProductAttribute_Attribute FOREIGN KEY (AttributeId) REFERENCES Attribute (Id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE Stock (
    Id         BIGINT NOT NULL AUTO_INCREMENT,
    ProductId  BIGINT NOT NULL,
    Quantity   INT    NOT NULL DEFAULT 0,
    Reserved   INT    NOT NULL DEFAULT 0,
    PRIMARY KEY (Id),
    CONSTRAINT UK_Stock_ProductId UNIQUE (ProductId),    -- veza 1:1 sa Product
    CONSTRAINT FK_Stock_Product FOREIGN KEY (ProductId) REFERENCES Product (Id) ON DELETE CASCADE,
    CONSTRAINT CK_Stock_Quantity CHECK (Quantity >= 0),
    CONSTRAINT CK_Stock_Reserved CHECK (Reserved >= 0 AND Reserved <= Quantity)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
