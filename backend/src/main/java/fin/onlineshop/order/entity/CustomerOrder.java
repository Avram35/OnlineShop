package fin.onlineshop.order.entity;

import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.common.ApiException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Tabela CustomerOrder. "Order" je rezervisana rec u SQL-u, zato CustomerOrder.
// Ime, telefon, adresa i stavke su kopije iz trenutka kupovine (POR-04): kasnije izmene ih ne menjaju.
@Entity
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String number;  // PO-2026-4821 

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserAccountId")   // prazno za gosta
    private UserAccount userAccount;

    private String customerEmail;

    private String recipientName;

    private String phone;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private OrderStatus status = OrderStatus.CREATED;

    private String shippingAddress;

    private BigDecimal subtotal;

    private BigDecimal shippingFee;

    private BigDecimal total;

    private LocalDateTime reservationExpiresAt;

    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<OrderStatusHistory> history = new ArrayList<>();

    protected CustomerOrder() {
        // za JPA
    }

    public CustomerOrder(String number, UserAccount userAccount, String customerEmail, String recipientName, String phone, String shippingAddress, LocalDateTime reservationExpiresAt) {
        this.number = number;
        this.userAccount = userAccount;
        this.customerEmail = customerEmail;
        this.recipientName = recipientName;
        this.phone = phone;
        this.shippingAddress = shippingAddress;
        this.reservationExpiresAt = reservationExpiresAt;
    }

    public void addItem(OrderItem item) { items.add(item); }

    // Ukupno = zbir stavki + dostava, uvek na serveru
    public void setAmounts(BigDecimal subtotal, BigDecimal shippingFee)
    {
        this.subtotal = subtotal;
        this.shippingFee = shippingFee;
        this.total = subtotal.add(shippingFee);
    }

    // prvi red u istoriji (FromStatus prazno)
    public void recordCreated(UserAccount changedBy)
    {
        history.add(new OrderStatusHistory(this, null, OrderStatus.CREATED, changedBy, null));
    }

    // Jedini nacin da se promeni status: proveri prelaz i upisi ko, kada, iz cega u sta.
    public void changeStatus(OrderStatus next, UserAccount changedBy, String comment)
    {
        if (!status.canChangeTo(next))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Nedozvoljena promena statusa: " + status + " -> " + next + "!");
        }
        history.add(new OrderStatusHistory(this, status, next, changedBy, comment));
        status = next;
    }

    public Long getId() { return id; }

    public String getNumber() { return number; }

    public UserAccount getUserAccount() { return userAccount; }

    public String getCustomerEmail() { return customerEmail; }

    public String getRecipientName() { return recipientName; }

    public String getPhone() { return phone; }

    public OrderStatus getStatus() { return status; }

    public String getShippingAddress() { return shippingAddress; }

    public BigDecimal getSubtotal() { return subtotal; }

    public BigDecimal getShippingFee() { return shippingFee; }

    public BigDecimal getTotal() { return total; }

    public LocalDateTime getReservationExpiresAt() { return reservationExpiresAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public List<OrderItem> getItems() { return items; }

    public List<OrderStatusHistory> getHistory() { return history; }
}
