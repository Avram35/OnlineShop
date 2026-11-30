package fin.onlineshop.order.dto;

import fin.onlineshop.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 201 posle potvrde kupovine. reservationExpiresAt: do kada mora da se plati.
public record OrderCreatedResponse(Long id, String number, OrderStatus status, BigDecimal total, LocalDateTime reservationExpiresAt) {
}
