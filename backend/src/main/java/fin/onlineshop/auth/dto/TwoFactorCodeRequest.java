package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TwoFactorCodeRequest(
        @NotBlank(message = "Unesite kod!")
        @Size(max = 20, message = "Najviše 20 znakova!")
        String code
) {
}
