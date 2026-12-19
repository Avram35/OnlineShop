package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// PUT /api/account/password
public record PasswordChangeRequest(
        @NotBlank(message = "Obavezno polje!")
        String currentPassword,

        @NotBlank(message = "Obavezno polje!")
        @Size(min = 10, max = 72, message = "Lozinka mora imati od 10 do 72 znaka!")
        String newPassword
) {
}
