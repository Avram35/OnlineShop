package fin.onlineshop.order.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;

// Tabela OrderItem. Naziv, cena i PDV su kopija iz kataloga u trenutku kupovine,
// pa kasnija promena cene ili naziva ne menja staru porudzbinu.
@Entity
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CustomerOrderId")
    private CustomerOrder order;

    private Long productId; // samo za izvestaje i vracanje robe na zalihu

    private String name;

    private BigDecimal price;

    private BigDecimal vatRate;

    private int quantity;

    protected OrderItem() {
        // za JPA
    }

    public OrderItem(CustomerOrder order, Long productId, String name, BigDecimal price, BigDecimal vatRate, int quantity) {
        this.order = order;
        this.productId = productId;
        this.name = name;
        this.price = price;
        this.vatRate = vatRate;
        this.quantity = quantity;
    }

    public Long getId() { return id; }

    public CustomerOrder getOrder() { return order; }

    public Long getProductId() { return productId; }

    public String getName() { return name; }

    public BigDecimal getPrice() { return price; }

    public BigDecimal getVatRate() { return vatRate; }

    public int getQuantity() { return quantity; }

    public BigDecimal getAmount() { return price.multiply(BigDecimal.valueOf(quantity)); }
}
