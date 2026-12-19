package fin.onlineshop.payment.entity;

import fin.onlineshop.order.entity.CustomerOrder;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Tabela Payment.
// Podaci o kartici se NE cuvaju: samo nacin, iznos, ishod i oznaka transakcije od provajdera.
// UK_Payment_TransactionId: ista transakcija se ne upisuje dvaput.
@Entity
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CustomerOrderId")
    private CustomerOrder order;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PaymentMethod method;

    private BigDecimal amount;

    private boolean successful;

    private String transactionId;     // prazno kad provajder nije odgovorio

    private LocalDateTime createdAt = LocalDateTime.now();

    protected Payment() {
        // za JPA
    }

    public Payment(CustomerOrder order, PaymentMethod method, BigDecimal amount, boolean successful, String transactionId) {
        this.order = order;
        this.method = method;
        this.amount = amount;
        this.successful = successful;
        this.transactionId = transactionId;
    }

    public Long getId() { return id; }

    public CustomerOrder getOrder() { return order; }

    public PaymentMethod getMethod() { return method; }

    public BigDecimal getAmount() { return amount; }

    public boolean isSuccessful() { return successful; }

    public String getTransactionId() { return transactionId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
