package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AccountDeleteRequest(
        @NotBlank(message = "Unesite lozinku!")
        @Size(max = 72, message = "Najviše 72 znaka!")
        String password
) {
}
