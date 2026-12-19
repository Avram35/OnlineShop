package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/auth/password-reset/request
public record PasswordResetRequest(
        @NotBlank(message = "Obavezno polje!")
        @Size(max = 254, message = "Email je predugačak!")
        String email
) {
}
