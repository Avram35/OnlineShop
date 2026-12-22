ALTER TABLE UserAccount
    ADD COLUMN TotpSecret    VARCHAR(255)  NULL,
    ADD COLUMN TotpEnabled   BOOLEAN       NOT NULL DEFAULT FALSE,
    ADD COLUMN TotpLastStep  BIGINT        NULL,
    ADD CONSTRAINT CK_UserAccount_Totp CHECK (TotpEnabled = FALSE OR TotpSecret IS NOT NULL);

CREATE TABLE BackupCode (
    Id             BIGINT    NOT NULL AUTO_INCREMENT,
    UserAccountId  BIGINT    NOT NULL,
    CodeHash       CHAR(64)  NOT NULL,
    UsedAt         DATETIME  NULL,
    PRIMARY KEY (Id),
    CONSTRAINT UK_BackupCode_UserAccountId_CodeHash UNIQUE (UserAccountId, CodeHash),
    CONSTRAINT FK_BackupCode_UserAccount FOREIGN KEY (UserAccountId) REFERENCES UserAccount (Id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
