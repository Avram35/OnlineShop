package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Obavezno polje!")
        @Size(max = 254, message = "Najviše 254 znaka!")
        String email,

        @NotBlank(message = "Obavezno polje!")
        @Size(max = 72, message = "Lozinka je predugačka!")
        String password
) {
}
