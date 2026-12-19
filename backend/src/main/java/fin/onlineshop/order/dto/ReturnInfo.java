package fin.onlineshop.order.dto;

import fin.onlineshop.shipping.entity.ReturnStatus;

import java.time.LocalDateTime;

// Zahtev za povracaj u detaljima porudzbine (kupac vidi da li je odobren i da li je roba primljena).
public record ReturnInfo(ReturnStatus status, String reason, LocalDateTime requestedAt, LocalDateTime processedAt, LocalDateTime receivedAt) {
}
