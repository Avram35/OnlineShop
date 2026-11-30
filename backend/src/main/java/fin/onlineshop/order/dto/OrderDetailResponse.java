package fin.onlineshop.order.dto;

import fin.onlineshop.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// GET /api/orders/{id} i POST /api/orders/track (MVP 7.3).
// shipment je null dok porudzbina nije poslata; popunjava ga grana za otpremu.
public record OrderDetailResponse(
        Long id,
        String number,
        OrderStatus status,
        LocalDateTime createdAt,
        LocalDateTime reservationExpiresAt,
        String recipientName,
        String phone,
        String address,
        String email,
        List<OrderItemResponse> items,
        BigDecimal subtotal,
        BigDecimal shippingFee,
        BigDecimal total,
        ShipmentResponse shipment,
        List<StatusChangeResponse> history
) {
}
