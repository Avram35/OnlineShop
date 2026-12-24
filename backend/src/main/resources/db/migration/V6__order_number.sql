ALTER TABLE CustomerOrder DROP CONSTRAINT CK_CustomerOrder_Number;

ALTER TABLE CustomerOrder
    ADD CONSTRAINT CK_CustomerOrder_Number CHECK (Number REGEXP '^PO-[0-9]{4}-([0-9]{4}|[2-9A-HJKMNP-Z]{8})$');
