package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TwoFactorConfirmRequest(
        @NotBlank(message = "Unesite lozinku!")
        @Size(max = 72, message = "Najviše 72 znaka!")
        String password,

        @NotBlank(message = "Unesite kod!")
        @Size(max = 20, message = "Najviše 20 znakova!")
        String code
) {
}
