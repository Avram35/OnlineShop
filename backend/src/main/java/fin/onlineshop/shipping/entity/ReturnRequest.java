package fin.onlineshop.shipping.entity;

import fin.onlineshop.auth.entity.UserAccount;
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
import jakarta.persistence.OneToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

// Tabela ReturnRequest: zahtev za povracaj cele porudzbine, najvise jedan po porudzbini.
// CK_ReturnRequest_Processing: odluka uvek ima vreme obrade, zahtev na cekanju nema.
@Entity
public class ReturnRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CustomerOrderId")
    private CustomerOrder order;

    private String reason;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private ReturnStatus status = ReturnStatus.REQUESTED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ProcessedById")   // moderator koji je odlucio
    private UserAccount processedBy;

    private LocalDateTime requestedAt = LocalDateTime.now();

    private LocalDateTime processedAt;

    private LocalDateTime receivedAt;     // kad je roba stigla (samo RECEIVED)

    protected ReturnRequest() {
        // za JPA
    }

    public ReturnRequest(CustomerOrder order, String reason) {
        this.order = order;
        this.reason = reason;
    }

    public void decide(ReturnStatus decision, UserAccount moderator)
    {
        this.status = decision;
        this.processedBy = moderator;
        this.processedAt = LocalDateTime.now();
    }

    // roba stigla; ko je primio vidi se u istoriji porudzbine
    public void markReceived()
    {
        this.status = ReturnStatus.RECEIVED;
        this.receivedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public CustomerOrder getOrder() { return order; }

    public String getReason() { return reason; }

    public ReturnStatus getStatus() { return status; }

    public UserAccount getProcessedBy() { return processedBy; }

    public LocalDateTime getRequestedAt() { return requestedAt; }

    public LocalDateTime getProcessedAt() { return processedAt; }

    public LocalDateTime getReceivedAt() { return receivedAt; }
}
