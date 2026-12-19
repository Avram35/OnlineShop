package fin.onlineshop.shipping.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// POST /api/moderator/orders/{id}/shipment  {"courier": "D Express", "trackingNumber": "DE123456"}
public record ShipmentRequest(
        @NotBlank(message = "Unesite kurirsku službu!")
        @Size(max = 100, message = "Najviše 100 znakova!")
        String courier,

        @NotBlank(message = "Unesite broj za praćenje!")
        @Size(max = 100, message = "Najviše 100 znakova!")
        @Pattern(regexp = "^[A-Za-z0-9 /-]+$", message = "Broj za praćenje sme imati slova, cifre, razmak, / i -!")
        String trackingNumber
) {
}
