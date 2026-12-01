package fin.onlineshop.payment.entity;

// CK_Payment_Method u bazi dozvoljava samo ove dve vrednosti
public enum PaymentMethod {
    CARD,               // simulirani provajder
    CASH_ON_DELIVERY    // pouzece: uplatu upisuje moderator kad kurir naplati 
}
