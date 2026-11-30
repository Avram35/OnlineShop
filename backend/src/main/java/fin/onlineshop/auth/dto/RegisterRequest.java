package fin.onlineshop.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/auth/register 
public record RegisterRequest(
        @NotBlank(message = "Obavezno polje!")
        @Size(max = 60, message = "Najviše 60 znakova!")
        String firstName,

        @NotBlank(message = "Obavezno polje!")
        @Size(max = 60, message = "Najviše 60 znakova!")
        String lastName,

        @NotBlank(message = "Obavezno polje!")
        @Email(message = "Neispravan email!")
        @Size(max = 254, message = "Email je predugačak!")
        String email,

        @NotBlank(message = "Obavezno polje!")
        @Size(min = 10, max = 72, message = "Lozinka mora imati od 10 do 72 znaka!")
        String password
) {
}
