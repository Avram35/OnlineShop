package fin.onlineshop.shipping.entity;

import fin.onlineshop.order.entity.CustomerOrder;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;

import java.time.LocalDateTime;

// Tabela Shipment: jedna posiljka po porudzbini (UK_Shipment_CustomerOrderId).
// Kupac vidi kurira i broj za pracenje. Od DeliveredAt tece rok od 14 dana za povracaj.
@Entity
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CustomerOrderId")
    private CustomerOrder order;

    private String courier;

    private String trackingNumber;

    private LocalDateTime shippedAt = LocalDateTime.now();

    private LocalDateTime deliveredAt;

    protected Shipment() {
        // za JPA
    }

    public Shipment(CustomerOrder order, String courier, String trackingNumber) {
        this.order = order;
        this.courier = courier;
        this.trackingNumber = trackingNumber;
    }

    public void markDelivered() { this.deliveredAt = LocalDateTime.now(); }

    public Long getId() { return id; }

    public CustomerOrder getOrder() { return order; }

    public String getCourier() { return courier; }

    public String getTrackingNumber() { return trackingNumber; }

    public LocalDateTime getShippedAt() { return shippedAt; }

    public LocalDateTime getDeliveredAt() { return deliveredAt; }
}
