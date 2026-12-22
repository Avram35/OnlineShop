CREATE TABLE AuditLog (
    Id             BIGINT       NOT NULL AUTO_INCREMENT,
    UserAccountId  BIGINT       NULL,
    Action         VARCHAR(60)  NOT NULL,
    Entity         VARCHAR(60)  NULL,
    OldValue       TEXT         NULL,
    NewValue       TEXT         NULL,
    IpAddress      VARCHAR(45)  NULL,
    CreatedAt      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (Id),
    CONSTRAINT FK_AuditLog_UserAccount FOREIGN KEY (UserAccountId) REFERENCES UserAccount (Id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE INDEX IX_AuditLog_Action ON AuditLog (Action);
CREATE INDEX IX_AuditLog_Entity ON AuditLog (Entity);

CREATE TRIGGER TR_AuditLog_NoUpdate BEFORE UPDATE ON AuditLog
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'AuditLog is append-only';

CREATE TRIGGER TR_AuditLog_NoDelete BEFORE DELETE ON AuditLog
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'AuditLog is append-only';
