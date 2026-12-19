package fin.onlineshop.payment.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Tabela Refund (V4): povracaj novca za jedno uspesno placanje.
// PLA-05: vise delimicnih je dozvoljeno, ali zbir ne sme preci uplaceni iznos (proverava RefundService, uz zakljucan red placanja).
@Entity
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PaymentId")
    private Payment payment;

    private BigDecimal amount;

    private LocalDateTime createdAt = LocalDateTime.now();

    protected Refund() {
        // za JPA
    }

    public Refund(Payment payment, BigDecimal amount) {
        this.payment = payment;
        this.amount = amount;
    }

    public Long getId() { return id; }

    public Payment getPayment() { return payment; }

    public BigDecimal getAmount() { return amount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
