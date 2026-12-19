package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/auth/password-reset/confirm. Pogresan ili prazan token daje poruku za link, ne gresku polja.
public record PasswordResetConfirmRequest(
        String token,

        @NotBlank(message = "Obavezno polje!")
        @Size(min = 10, max = 72, message = "Lozinka mora imati od 10 do 72 znaka!")
        String newPassword
) {
}
