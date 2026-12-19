package fin.onlineshop.order.dto;

import java.time.LocalDateTime;

// Posiljka: kupac vidi kurira i broj za pracenje. Popunjava se u grani za otpremu.
public record ShipmentResponse(String courier, String trackingNumber, LocalDateTime shippedAt, LocalDateTime deliveredAt) {
}
