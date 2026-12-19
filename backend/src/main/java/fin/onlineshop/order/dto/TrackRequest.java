package fin.onlineshop.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/orders/track: gost prati porudzbinu. POST, da email ne ide u URL (i u logove).
public record TrackRequest(
        @NotBlank(message = "Unesite broj porudžbine!")
        @Size(max = 20, message = "Neispravan broj porudžbine!")
        String number,

        @NotBlank(message = "Unesite email!")
        @Size(max = 254, message = "Najviše 254 znaka!")
        String email
) {
}
