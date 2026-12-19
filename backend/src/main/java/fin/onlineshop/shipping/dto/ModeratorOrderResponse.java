package fin.onlineshop.shipping.dto;

import fin.onlineshop.order.dto.OrderDetailResponse;
import fin.onlineshop.payment.entity.PaymentMethod;

import java.math.BigDecimal;

// Detalji za moderatora: ista porudzbina kao za kupca + kako je placeno i koliko je vraceno.
public record ModeratorOrderResponse(OrderDetailResponse order, PaymentMethod paymentMethod, boolean paid, BigDecimal refunded) {
}
