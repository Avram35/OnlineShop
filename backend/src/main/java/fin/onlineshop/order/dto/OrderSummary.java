package fin.onlineshop.order.dto;

import fin.onlineshop.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Jedan red u listi "Moje porudzbine"
public record OrderSummary(Long id, String number, OrderStatus status, LocalDateTime createdAt, BigDecimal total) {
}
