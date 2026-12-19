package fin.onlineshop.order.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// POST /api/orders: potvrda kupovine. Stavke i cene se NE salju: uzimaju se iz korpe i baze.
// email je obavezan samo za gosta; prijavljenom kupcu se uzima email naloga.
public record CheckoutRequest(
        @NotBlank(message = "Unesite ime primaoca!")
        @Size(min = 2, max = 120, message = "Ime mora imati od 2 do 120 znakova!")
        String recipientName,

        // isto pravilo kao CK_CustomerOrder_Phone u bazi
        @NotBlank(message = "Unesite telefon!")
        @Pattern(regexp = "^[+]?[0-9 /-]{6,20}$", message = "Telefon sme imati samo cifre, razmak, / i - (6 do 20 znakova)!")
        String phone,

        @NotBlank(message = "Unesite adresu!")
        @Size(max = 500, message = "Najviše 500 znakova!")
        String address,

        @Email(message = "Neispravan email!")
        @Size(max = 254, message = "Najviše 254 znaka!")
        String email
) {
}
