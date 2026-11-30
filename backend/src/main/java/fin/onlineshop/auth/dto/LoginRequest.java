package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;

// POST /api/auth/login
public record LoginRequest(
        @NotBlank(message = "Obavezno polje!")
        String email,

        @NotBlank(message = "Obavezno polje!")
        String password
) {
}
