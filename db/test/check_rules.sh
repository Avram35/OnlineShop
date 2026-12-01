#!/bin/bash
# Database rule checks (CHECK, UNIQUE, FK, user privileges, stock reservation).
# Run on a FRESH database after V1-V4 and the sample data (V100__sample_data); the checks insert rows:
#   bash db/test/check_rules.sh <db-container-name>
# Expected last line: "TOTAL: 75 passed, 0 failed".
CONTAINER=${1:-mvp-test-db}
# t <expected: OK|ERR> <description> <sql> [text that must appear in the output]
pass=0; fail=0
t() {
  out=$(docker exec "$CONTAINER" mariadb -ushop_app -pchange_me_app onlineshop -N -e "$3" 2>&1); rc=$?
  if [ "$1" = OK ] && [ $rc -eq 0 ]; then r=PASS; elif [ "$1" = ERR ] && [ $rc -ne 0 ]; then r=PASS; else r=FAIL; fi
  # an OK check fails if the query returns WRONG, or if the expected text (4th argument) is missing
  if [ $r = PASS ] && [ "$1" = OK ]; then
    case "$out" in *WRONG*) r=FAIL ;; esac
    if [ -n "$4" ]; then case "$out" in *"$4"*) ;; *) r=FAIL ;; esac; fi
  fi
  [ $r = PASS ] && pass=$((pass+1)) || fail=$((fail+1))
  printf '%s | %-3s | %s | %s\n' "$r" "$1" "$2" "$(echo "$out" | tr '\n' ' ' | cut -c1-110)"
}
H='$2a$10$abcdefghijklmnopqrstuv1234567890abcdefghijklmnopqrstu'
# --- Accounts
t OK  "insert customer" "INSERT INTO UserAccount (Email,PasswordHash,FirstName,LastName) VALUES ('ana@test.rs','$H','Ana','A')"
t OK  "insert moderator" "INSERT INTO UserAccount (Email,PasswordHash,FirstName,LastName,Role) VALUES ('mod@test.rs','$H','Mod','M','MODERATOR')"
t ERR "unknown role" "INSERT INTO UserAccount (Email,PasswordHash,FirstName,LastName,Role) VALUES ('x@test.rs','$H','X','X','GUEST')"
t ERR "same email twice" "INSERT INTO UserAccount (Email,PasswordHash,FirstName,LastName) VALUES ('ana@test.rs','$H','Ana','B')"
t ERR "same email, different case" "INSERT INTO UserAccount (Email,PasswordHash,FirstName,LastName) VALUES ('ANA@test.rs','$H','Ana','C')"
t OK  "reset token" "INSERT INTO PasswordResetToken (UserAccountId,TokenHash,ExpiresAt) VALUES (1,REPEAT('a',64),NOW()+INTERVAL 1 HOUR)"
t ERR "same token twice" "INSERT INTO PasswordResetToken (UserAccountId,TokenHash,ExpiresAt) VALUES (2,REPEAT('a',64),NOW())"
# --- Catalog
t ERR "negative price" "INSERT INTO Product (CategoryId,Name,Price) VALUES (2,'X',-1)"
t ERR "VAT 150" "INSERT INTO Product (CategoryId,Name,Price,VatRate) VALUES (2,'X',1,150)"
t ERR "unknown category" "INSERT INTO Product (CategoryId,Name,Price) VALUES (99,'X',1)"
t ERR "delete category that has subcategories" "DELETE FROM Category WHERE Id=4"
t ERR "same attribute twice" "INSERT INTO Attribute (Name,Value) VALUES ('Boja','Crna')"
t ERR "same product-attribute pair twice" "INSERT INTO ProductAttribute (ProductId,AttributeId) VALUES (1,1)"
t ERR "second stock row for one product" "INSERT INTO Stock (ProductId,Quantity) VALUES (1,5)"
t ERR "reserved above quantity" "UPDATE Stock SET Reserved=13 WHERE ProductId=1"
t ERR "negative quantity" "UPDATE Stock SET Quantity=-1 WHERE ProductId=1"
# --- Reservation (product 2 has 3 units)
t OK  "reserve 2 of 3 -> ROW_COUNT" "UPDATE Stock SET Reserved=Reserved+2 WHERE ProductId=2 AND Quantity-Reserved>=2; SELECT IF(ROW_COUNT()=1,'ok','WRONG')"
t OK  "reserve 2 more -> ROW_COUNT" "UPDATE Stock SET Reserved=Reserved+2 WHERE ProductId=2 AND Quantity-Reserved>=2; SELECT IF(ROW_COUNT()=0,'ok','WRONG')"
# --- Cart
t ERR "cart without owner" "INSERT INTO Cart (UserAccountId,SessionToken) VALUES (NULL,NULL)"
t OK  "guest cart" "INSERT INTO Cart (SessionToken) VALUES (REPEAT('b',64))"
t OK  "customer cart" "INSERT INTO Cart (UserAccountId) VALUES (1)"
t ERR "second cart for the same customer" "INSERT INTO Cart (UserAccountId) VALUES (1)"
t OK  "cart item" "INSERT INTO CartItem (CartId,ProductId,Quantity) VALUES (2,1,1)"
t ERR "cart item quantity 0" "INSERT INTO CartItem (CartId,ProductId,Quantity) VALUES (2,3,0)"
t ERR "same product twice in cart" "INSERT INTO CartItem (CartId,ProductId,Quantity) VALUES (2,1,2)"
t OK  "guest logs in: cart gets UserAccountId" "UPDATE Cart SET UserAccountId=2, SessionToken=NULL WHERE Id=1"
# --- Orders
t ERR "Total != Subtotal + ShippingFee" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-0001','ana@test.rs','064 123 4567','Petar Petrović','Adresa 1',19980,350,20000,NOW()+INTERVAL 30 MINUTE)"
t ERR "unknown status" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,Status,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-0001','ana@test.rs','064 123 4567','Petar Petrović','PAID','Adresa 1',100,0,100,NOW())"
t OK  "valid order" "INSERT INTO CustomerOrder (Number,UserAccountId,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-0001',1,'ana@test.rs','064 123 4567','Petar Petrović','Adresa 1',19980,350,20330,NOW()+INTERVAL 30 MINUTE)"
t ERR "same order number twice" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-0001','b@test.rs','064 123 4567','Petar Petrović','A',1,0,1,NOW())"
t ERR "number is not PO-YYYY-NNNN" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-12','c@test.rs','064 123 4567','Petar Petrović','A',1,0,1,NOW())"
t ERR "phone with letters" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-4821','c@test.rs','nema telefon','Petar Petrović','A',1,0,1,NOW())"
t ERR "phone too short" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-4821','c@test.rs','064','Petar Petrović','A',1,0,1,NOW())"
t OK  "phone +381 64 123 4567, guest" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-4821','c@test.rs','+381 64 123 4567','Petar Petrović','A',1,0,1,NOW()+INTERVAL 30 MINUTE)"
t OK  "order item" "INSERT INTO OrderItem (CustomerOrderId,ProductId,Name,Price,VatRate,Quantity) VALUES (1,2,'Patike Air crne 43',9990,20,2)"
t ERR "order item quantity 0" "INSERT INTO OrderItem (CustomerOrderId,ProductId,Name,Price,VatRate,Quantity) VALUES (1,1,'X',1,20,0)"
t OK  "first history row" "INSERT INTO OrderStatusHistory (CustomerOrderId,FromStatus,ToStatus,ChangedById) VALUES (1,NULL,'CREATED',1)"
t ERR "delete product that is in an order" "DELETE FROM Product WHERE Id=2"
t ERR "delete customer who has an order" "DELETE FROM UserAccount WHERE Id=1"
# --- Payment
t ERR "unknown payment method" "INSERT INTO Payment (CustomerOrderId,Method,Amount,Successful) VALUES (1,'PAYPAL',20330,1)"
t ERR "amount 0" "INSERT INTO Payment (CustomerOrderId,Method,Amount,Successful) VALUES (1,'CARD',0,1)"
t OK  "card payment" "INSERT INTO Payment (CustomerOrderId,Method,Amount,Successful,TransactionId) VALUES (1,'CARD',20330,1,'tx-123')"
t ERR "same transaction twice (PLA-04)" "INSERT INTO Payment (CustomerOrderId,Method,Amount,Successful,TransactionId) VALUES (1,'CARD',20330,1,'tx-123')"
t OK  "two cash payments without TransactionId" "INSERT INTO Payment (CustomerOrderId,Method,Amount,Successful) VALUES (1,'CASH_ON_DELIVERY',100,1),(1,'CASH_ON_DELIVERY',100,1)"
t OK  "move to PROCESSING" "UPDATE CustomerOrder SET Status='PROCESSING' WHERE Id=1"
# --- Shipping
t OK  "shipping removes stock" "UPDATE Stock SET Quantity=Quantity-2, Reserved=Reserved-2 WHERE ProductId=2; SELECT Quantity,Reserved FROM Stock WHERE ProductId=2"
t ERR "delivered before shipped" "INSERT INTO Shipment (CustomerOrderId,Courier,TrackingNumber,ShippedAt,DeliveredAt) VALUES (1,'Courier','BP1',NOW(),NOW()-INTERVAL 1 DAY)"
t OK  "shipment" "INSERT INTO Shipment (CustomerOrderId,Courier,TrackingNumber) VALUES (1,'Courier','BP1')"
t ERR "second shipment for the same order" "INSERT INTO Shipment (CustomerOrderId,Courier,TrackingNumber) VALUES (1,'Courier','BP2')"
t OK  "delivered" "UPDATE Shipment SET DeliveredAt=NOW()+INTERVAL 1 SECOND WHERE CustomerOrderId=1; UPDATE CustomerOrder SET Status='DELIVERED' WHERE Id=1"
# --- Returns
t ERR "approved without ProcessedAt" "INSERT INTO ReturnRequest (CustomerOrderId,Reason,Status) VALUES (1,'Ne odgovara','APPROVED')"
t ERR "requested with ProcessedAt" "INSERT INTO ReturnRequest (CustomerOrderId,Reason,ProcessedAt) VALUES (1,'Ne odgovara',NOW())"
t OK  "return request" "INSERT INTO ReturnRequest (CustomerOrderId,Reason) VALUES (1,'Ne odgovara velicina')"
t ERR "second return request for the same order" "INSERT INTO ReturnRequest (CustomerOrderId,Reason) VALUES (1,'Opet')"
t OK  "moderator approves" "UPDATE ReturnRequest SET Status='APPROVED', ProcessedById=2, ProcessedAt=NOW() WHERE CustomerOrderId=1"
t OK  "refund total check (FOR UPDATE)" "START TRANSACTION; SELECT Amount FROM Payment WHERE Id=1 FOR UPDATE; SELECT COALESCE(SUM(Amount),0) FROM Refund WHERE PaymentId=1; INSERT INTO Refund (PaymentId,Amount) VALUES (1,20330); COMMIT"
t ERR "refund 0" "INSERT INTO Refund (PaymentId,Amount) VALUES (1,0)"
# --- Reservation expiry uses an index
t OK  "EXPLAIN expiry query" "EXPLAIN SELECT Id FROM CustomerOrder WHERE Status='CREATED' AND ReservationExpiresAt < NOW()" IX_CustomerOrder_Status_ReservationExpiresAt
# --- No account lockout (BEZ-01); V5 checks (LoginAttempt, TotpSecret, AuditLog) come back with V5
t ERR "no lockout column (account is never locked)" "SELECT ZakljucanDo FROM UserAccount"
# --- English enum values
t ERR "old Serbian role KUPAC" "INSERT INTO UserAccount (Email,PasswordHash,FirstName,LastName,Role) VALUES ('k@test.rs','$H','K','K','KUPAC')"
t ERR "blank recipient name" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-7001','c@test.rs','064 123 4567','  ','A',1,0,1,NOW())"
t ERR "old status KREIRANA" "INSERT INTO CustomerOrder (Number,CustomerEmail,Phone,RecipientName,Status,ShippingAddress,Subtotal,ShippingFee,Total,ReservationExpiresAt) VALUES ('PO-2026-7002','c@test.rs','064 123 4567','Ana','KREIRANA','A',1,0,1,NOW())"
# --- Catalog: paging and filters (sample data: 18 active products)
t OK  "active products = 18" "SELECT IF(COUNT(*)=18,'ok','WRONG') FROM Product WHERE Active=TRUE"
t OK  "page 2 of 12, by price: 6 rows" "SELECT IF(COUNT(*)=6,'ok','WRONG') FROM (SELECT Id FROM Product WHERE Active=TRUE ORDER BY Price, Id LIMIT 12 OFFSET 12) s"
t OK  "cheapest active is Logitech K120" "SELECT IF(Name='Logitech K120','ok','WRONG') FROM Product WHERE Active=TRUE ORDER BY Price, Id LIMIT 1"
t OK  "filter RAM 16 GB and (Crna or Srebrna) = 6,8,9" "SELECT IF(GROUP_CONCAT(p.Id ORDER BY p.Id)='6,8,9','ok','WRONG') FROM Product p WHERE p.Active=TRUE AND EXISTS (SELECT 1 FROM ProductAttribute pk WHERE pk.ProductId=p.Id AND pk.AttributeId IN (6)) AND EXISTS (SELECT 1 FROM ProductAttribute pk WHERE pk.ProductId=p.Id AND pk.AttributeId IN (1,4))"
t OK  "category Audio with subcategories = 3 products" "SELECT IF(COUNT(*)=3,'ok','WRONG') FROM Product WHERE Active=TRUE AND CategoryId IN (SELECT Id FROM Category WHERE Id=4 OR ParentId=4)"
t OK  "attributes for filters, grouped by name" "SELECT IF(COUNT(DISTINCT Name)=5,'ok','WRONG') FROM Attribute"
t OK  "sort by price uses index" "EXPLAIN SELECT Id FROM Product ORDER BY Price LIMIT 12" IX_Product_Price
# --- App user privileges
t ERR "app user: DROP TABLE" "DROP TABLE Refund"
t ERR "app user: ALTER TABLE" "ALTER TABLE UserAccount ADD COLUMN X INT"
t ERR "app user: CREATE TABLE" "CREATE TABLE X (Id INT)"
# --- Name case sensitivity (Linux)
t ERR "lower-case table name (useraccount)" "SELECT COUNT(*) FROM useraccount"
t OK  "lower-case column name (email)" "SELECT email FROM UserAccount LIMIT 1"
# --- Serbian characters
t OK  "Cyrillic and Latin text" "SELECT Name FROM Category WHERE Id=6; INSERT INTO Attribute (Name,Value) VALUES ('Materijal','Кожа'); SELECT Value FROM Attribute WHERE Name='Materijal'"
echo "TOTAL: $pass passed, $fail failed"
