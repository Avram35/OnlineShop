-- V4: placanje, refundacija, isporuka i povracaj (MVP)

CREATE TABLE Payment (
    Id               BIGINT        NOT NULL AUTO_INCREMENT,
    CustomerOrderId  BIGINT        NOT NULL,
    Method           VARCHAR(20)   NOT NULL,
    Amount           DECIMAL(12,2) NOT NULL,
    Successful       BOOLEAN       NOT NULL,
    TransactionId    VARCHAR(64)   NULL,             -- od provajdera; prazno kod pouzeca
    CreatedAt        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (Id),
    CONSTRAINT UK_Payment_TransactionId UNIQUE (TransactionId),  
    CONSTRAINT FK_Payment_CustomerOrder FOREIGN KEY (CustomerOrderId) REFERENCES CustomerOrder (Id),
    CONSTRAINT CK_Payment_Method CHECK (Method IN ('CARD', 'CASH_ON_DELIVERY')),
    CONSTRAINT CK_Payment_Amount CHECK (Amount > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE Refund (
    Id         BIGINT        NOT NULL AUTO_INCREMENT,
    PaymentId  BIGINT        NOT NULL,
    Amount     DECIMAL(12,2) NOT NULL,               -- zbir po placanju <= Payment.Amount (proverava servis)
    CreatedAt  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (Id),
    CONSTRAINT FK_Refund_Payment FOREIGN KEY (PaymentId) REFERENCES Payment (Id),
    CONSTRAINT CK_Refund_Amount CHECK (Amount > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE Shipment (
    Id               BIGINT       NOT NULL AUTO_INCREMENT,
    CustomerOrderId  BIGINT       NOT NULL,
    Courier          VARCHAR(100) NOT NULL,
    TrackingNumber   VARCHAR(100) NOT NULL,
    ShippedAt        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    DeliveredAt      DATETIME     NULL,              -- od nje tece rok od 14 dana
    PRIMARY KEY (Id),
    CONSTRAINT UK_Shipment_CustomerOrderId UNIQUE (CustomerOrderId),
    CONSTRAINT FK_Shipment_CustomerOrder FOREIGN KEY (CustomerOrderId) REFERENCES CustomerOrder (Id),
    CONSTRAINT CK_Shipment_Dates CHECK (DeliveredAt IS NULL OR DeliveredAt >= ShippedAt)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE ReturnRequest (
    Id               BIGINT        NOT NULL AUTO_INCREMENT,
    CustomerOrderId  BIGINT        NOT NULL,
    Reason           VARCHAR(1000) NOT NULL,
    Status           VARCHAR(10)   NOT NULL DEFAULT 'REQUESTED',
    ProcessedById    BIGINT        NULL,             -- moderator koji je odlucio
    RequestedAt      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ProcessedAt      DATETIME      NULL,
    PRIMARY KEY (Id),
    CONSTRAINT UK_ReturnRequest_CustomerOrderId UNIQUE (CustomerOrderId),
    CONSTRAINT FK_ReturnRequest_CustomerOrder FOREIGN KEY (CustomerOrderId) REFERENCES CustomerOrder (Id),
    CONSTRAINT FK_ReturnRequest_ProcessedBy FOREIGN KEY (ProcessedById) REFERENCES UserAccount (Id),
    CONSTRAINT CK_ReturnRequest_Status CHECK (Status IN ('REQUESTED', 'APPROVED', 'REJECTED')),
    CONSTRAINT CK_ReturnRequest_Processing CHECK ((Status = 'REQUESTED' AND ProcessedAt IS NULL) OR (Status <> 'REQUESTED' AND ProcessedAt IS NOT NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- lista zahteva za moderatora: filter po statusu, najstariji prvi
CREATE INDEX IX_ReturnRequest_Status_RequestedAt ON ReturnRequest (Status, RequestedAt);
