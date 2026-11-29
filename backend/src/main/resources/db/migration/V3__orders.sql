-- V3: korpa i porudzbina (MVP)

CREATE TABLE Cart (
    Id             BIGINT   NOT NULL AUTO_INCREMENT,
    UserAccountId  BIGINT   NULL,                    -- prazno za gosta
    SessionToken   CHAR(64) NULL,                    -- nasumican token iz kolacica (gost)
    UpdatedAt      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (Id),
    CONSTRAINT UK_Cart_UserAccountId UNIQUE (UserAccountId),   -- jedan nalog = najvise jedna korpa
    CONSTRAINT UK_Cart_SessionToken UNIQUE (SessionToken),
    CONSTRAINT FK_Cart_UserAccount FOREIGN KEY (UserAccountId) REFERENCES UserAccount (Id), 
    CONSTRAINT CK_Cart_Owner CHECK (UserAccountId IS NOT NULL OR SessionToken IS NOT NULL)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE CartItem (
    Id         BIGINT NOT NULL AUTO_INCREMENT,
    CartId     BIGINT NOT NULL,
    ProductId  BIGINT NOT NULL,
    Quantity   INT    NOT NULL,
    PRIMARY KEY (Id),
    CONSTRAINT UK_CartItem_CartId_ProductId UNIQUE (CartId, ProductId),  
    CONSTRAINT FK_CartItem_Cart FOREIGN KEY (CartId) REFERENCES Cart (Id) ON DELETE CASCADE,
    CONSTRAINT FK_CartItem_Product FOREIGN KEY (ProductId) REFERENCES Product (Id),
    CONSTRAINT CK_CartItem_Quantity CHECK (Quantity > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE CustomerOrder (
    Id                    BIGINT        NOT NULL AUTO_INCREMENT,
    Number                VARCHAR(20)   NOT NULL,    
    UserAccountId         BIGINT        NULL,        -- prazno za gosta
    CustomerEmail         VARCHAR(254)  NOT NULL,
    RecipientName         VARCHAR(120)  NOT NULL,    -- kome kurir nosi paket
    Phone                 VARCHAR(30)   NOT NULL,    -- za kurira; kopija kao i adresa
    Status                VARCHAR(20)   NOT NULL DEFAULT 'CREATED',
    ShippingAddress       VARCHAR(500)  NOT NULL,    
    Subtotal              DECIMAL(12,2) NOT NULL,
    ShippingFee           DECIMAL(12,2) NOT NULL,    -- 490.00 iz podesavanja (shop.shipping-fee)
    Total                 DECIMAL(12,2) NOT NULL,
    ReservationExpiresAt  DATETIME      NOT NULL,    
    CreatedAt             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (Id),
    CONSTRAINT UK_CustomerOrder_Number UNIQUE (Number),
    CONSTRAINT FK_CustomerOrder_UserAccount FOREIGN KEY (UserAccountId) REFERENCES UserAccount (Id),
    CONSTRAINT CK_CustomerOrder_Number CHECK (Number REGEXP '^PO-[0-9]{4}-[0-9]{4}$'),
    CONSTRAINT CK_CustomerOrder_RecipientName CHECK (CHAR_LENGTH(TRIM(RecipientName)) >= 2),
    CONSTRAINT CK_CustomerOrder_Phone CHECK (Phone REGEXP '^[+]?[0-9 /-]{6,20}$'),  
    CONSTRAINT CK_CustomerOrder_Status CHECK (Status IN ('CREATED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'RETURNED')),
    CONSTRAINT CK_CustomerOrder_Amounts CHECK (Subtotal >= 0 AND ShippingFee >= 0 AND Total = Subtotal + ShippingFee)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- zakazani posao trazi: Status = 'CREATED' AND ReservationExpiresAt < sada
CREATE INDEX IX_CustomerOrder_Status_ReservationExpiresAt ON CustomerOrder (Status, ReservationExpiresAt);
-- lista za moderatora: filter po statusu, najnovije prve, stranicu po stranicu
CREATE INDEX IX_CustomerOrder_Status_CreatedAt ON CustomerOrder (Status, CreatedAt);

CREATE TABLE OrderItem (
    Id               BIGINT        NOT NULL AUTO_INCREMENT,
    CustomerOrderId  BIGINT        NOT NULL,
    ProductId        BIGINT        NOT NULL,         -- samo za izvestaje
    Name             VARCHAR(200)  NOT NULL,         -- kopija iz kataloga (POR-04)
    Price            DECIMAL(12,2) NOT NULL,         -- kopija iz kataloga
    VatRate          DECIMAL(5,2)  NOT NULL,
    Quantity         INT           NOT NULL,
    PRIMARY KEY (Id),
    CONSTRAINT UK_OrderItem_CustomerOrderId_ProductId UNIQUE (CustomerOrderId, ProductId),
    CONSTRAINT FK_OrderItem_CustomerOrder FOREIGN KEY (CustomerOrderId) REFERENCES CustomerOrder (Id) ON DELETE CASCADE,
    CONSTRAINT FK_OrderItem_Product FOREIGN KEY (ProductId) REFERENCES Product (Id),
    CONSTRAINT CK_OrderItem_Quantity CHECK (Quantity > 0),
    CONSTRAINT CK_OrderItem_Price CHECK (Price >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE OrderStatusHistory (
    Id               BIGINT       NOT NULL AUTO_INCREMENT,
    CustomerOrderId  BIGINT       NOT NULL,
    FromStatus       VARCHAR(20)  NULL,              -- prazno za prvi red
    ToStatus         VARCHAR(20)  NOT NULL,
    ChangedById      BIGINT       NULL,              -- ko je promenio; prazno kad menja sistem ili gost
    Comment          VARCHAR(500) NULL,
    ChangedAt        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (Id),
    CONSTRAINT FK_OrderStatusHistory_CustomerOrder FOREIGN KEY (CustomerOrderId) REFERENCES CustomerOrder (Id) ON DELETE CASCADE,
    CONSTRAINT FK_OrderStatusHistory_ChangedBy FOREIGN KEY (ChangedById) REFERENCES UserAccount (Id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
