package fin.onlineshop.payment.dto;

import fin.onlineshop.payment.entity.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

// POST /api/orders/{id}/payment  {"method": "CARD", "card": {...}}  ili  {"method": "CASH_ON_DELIVERY"}
// Iznos se NE salje: uvek je ukupno iz porudzbine.
public record PaymentRequest(
        @NotNull(message = "Izaberite način plaćanja!")
        PaymentMethod method,

        @Valid
        CardRequest card
) {
}
