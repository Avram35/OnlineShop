-- Povracaj u dva koraka: APPROVED (kupac salje robu) -> RECEIVED (roba stigla: zaliha i refundacija).
ALTER TABLE ReturnRequest ADD COLUMN ReceivedAt DATETIME NULL AFTER ProcessedAt;

ALTER TABLE ReturnRequest DROP CONSTRAINT CK_ReturnRequest_Status;

-- dosadasnji odobreni zahtevi su vec vraceni na zalihu i refundirani, znaci roba je primljena
UPDATE ReturnRequest SET Status = 'RECEIVED', ReceivedAt = ProcessedAt WHERE Status = 'APPROVED';

ALTER TABLE ReturnRequest ADD CONSTRAINT CK_ReturnRequest_Status CHECK (Status IN ('REQUESTED', 'APPROVED', 'RECEIVED', 'REJECTED'));
ALTER TABLE ReturnRequest ADD CONSTRAINT CK_ReturnRequest_Received CHECK ((Status = 'RECEIVED' AND ReceivedAt IS NOT NULL) OR (Status <> 'RECEIVED' AND ReceivedAt IS NULL));
