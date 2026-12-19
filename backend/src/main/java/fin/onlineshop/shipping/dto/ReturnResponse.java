package fin.onlineshop.shipping.dto;

import fin.onlineshop.shipping.entity.ReturnStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Zahtev za povracaj u listi moderatora i posle odluke. processedAt: odobren ili odbijen; receivedAt: roba stigla. refunded: koliko je novca vraceno (0 ako nije placeno ili je odbijen).
public record ReturnResponse(Long id, Long orderId, String orderNumber, String reason, ReturnStatus status, LocalDateTime requestedAt, LocalDateTime processedAt, LocalDateTime receivedAt, BigDecimal refunded) {
}
