package fin.onlineshop.order.entity;

import fin.onlineshop.auth.entity.UserAccount;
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

import java.time.LocalDateTime;

// Tabela OrderStatusHistory: svaka promena statusa, ko, kada, iz cega u sta.
// Redovi se samo dodaju, nikad ne menjaju.
@Entity
public class OrderStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CustomerOrderId")
    private CustomerOrder order;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private OrderStatus fromStatus;// prazno za prvi red

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private OrderStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ChangedById")// prazno kad menja sistem (istek rezervacije) ili gost
    private UserAccount changedBy;

    private String comment;

    private LocalDateTime changedAt = LocalDateTime.now();

    protected OrderStatusHistory() {
        // za JPA
    }

    OrderStatusHistory(CustomerOrder order, OrderStatus fromStatus, OrderStatus toStatus, UserAccount changedBy, String comment) {
        this.order = order;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.comment = comment;
    }

    public Long getId() { return id; }

    public OrderStatus getFromStatus() { return fromStatus; }

    public OrderStatus getToStatus() { return toStatus; }

    public UserAccount getChangedBy() { return changedBy; }

    public String getComment() { return comment; }

    public LocalDateTime getChangedAt() { return changedAt; }
}
