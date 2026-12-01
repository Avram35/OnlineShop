package fin.onlineshop.shipping.entity;

// CK_ReturnRequest_Status: samo ove tri vrednosti
public enum ReturnStatus {
    REQUESTED,   // ceka moderatora
    APPROVED,    // roba vracena na zalihu, refundacija uradjena, porudzbina RETURNED
    REJECTED     // porudzbina ostaje DELIVERED
}
