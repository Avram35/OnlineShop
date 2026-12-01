package fin.onlineshop.shipping.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/orders/{id}/return  {"reason": "..."} (POV-01)
public record ReturnCreateRequest(
        @NotBlank(message = "Unesite razlog povraćaja!")
        @Size(min = 5, max = 1000, message = "Razlog mora imati od 5 do 1000 znakova!")
        String reason
) {
}
