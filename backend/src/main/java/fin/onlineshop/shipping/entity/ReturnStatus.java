package fin.onlineshop.shipping.entity;

// CK_ReturnRequest_Status: samo ove cetiri vrednosti
public enum ReturnStatus {
    REQUESTED,   // ceka moderatora
    APPROVED,    // odobren, kupac salje robu; porudzbina i dalje DELIVERED
    RECEIVED,    // roba stigla: vracena na zalihu, refundacija uradjena, porudzbina RETURNED
    REJECTED     // porudzbina ostaje DELIVERED
}
