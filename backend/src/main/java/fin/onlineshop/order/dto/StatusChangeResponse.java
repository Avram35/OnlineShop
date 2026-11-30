package fin.onlineshop.order.dto;

import fin.onlineshop.order.entity.OrderStatus;

import java.time.LocalDateTime;

// red istorije za kupca (bez toga ko je menjao: to vide samo zaposleni)
public record StatusChangeResponse(OrderStatus fromStatus, OrderStatus toStatus, LocalDateTime changedAt) {
}
