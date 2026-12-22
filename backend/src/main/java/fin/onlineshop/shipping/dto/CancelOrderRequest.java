package fin.onlineshop.shipping.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelOrderRequest(
        @NotBlank(message = "Unesite razlog!")
        @Size(max = 300, message = "Najviše 300 znakova!")
        String reason
) {
}
