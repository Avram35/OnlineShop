-- V1: nalozi (MVP)

CREATE TABLE UserAccount (
    Id            BIGINT       NOT NULL AUTO_INCREMENT,
    Email         VARCHAR(254) NOT NULL,
    PasswordHash  VARCHAR(100) NOT NULL,             -- BCrypt hes (60 znakova)
    FirstName     VARCHAR(60)  NOT NULL,
    LastName      VARCHAR(60)  NOT NULL,
    Role          VARCHAR(20)  NOT NULL DEFAULT 'CUSTOMER',
    Active        BOOLEAN      NOT NULL DEFAULT TRUE,
    DeletedAt     DATETIME     NULL,                 -- LIP-01: nalog anonimizovan
    PRIMARY KEY (Id),
    CONSTRAINT UK_UserAccount_Email UNIQUE (Email),
    CONSTRAINT CK_UserAccount_Role CHECK (Role IN ('CUSTOMER', 'MODERATOR', 'ADMIN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE PasswordResetToken (
    Id             BIGINT   NOT NULL AUTO_INCREMENT,
    UserAccountId  BIGINT   NOT NULL,
    TokenHash      CHAR(64) NOT NULL,                -- SHA-256 tokena, sam token se ne cuva
    ExpiresAt      DATETIME NOT NULL,                -- sada + 1 sat (NAL-03)
    Used           BOOLEAN  NOT NULL DEFAULT FALSE,
    PRIMARY KEY (Id),
    CONSTRAINT UK_PasswordResetToken_TokenHash UNIQUE (TokenHash),
    CONSTRAINT FK_PasswordResetToken_UserAccount FOREIGN KEY (UserAccountId) REFERENCES UserAccount (Id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
