package fin.onlineshop.shipping.dto;

import fin.onlineshop.order.entity.OrderStatus;
import fin.onlineshop.payment.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Jedan red u listi za moderatora. paymentMethod/paid: da zna da li kurir naplacuje pouzece.
public record ModeratorOrderItem(Long id, String number, OrderStatus status, LocalDateTime createdAt, String recipientName, BigDecimal total, PaymentMethod paymentMethod, boolean paid) {
}
