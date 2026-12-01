package fin.onlineshop.payment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Podaci o kartici: idu samo provajderu i nigde se ne cuvaju ni ne loguju.
public record CardRequest(
        @NotBlank(message = "Unesite broj kartice!")
        @Pattern(regexp = "^[0-9 ]{12,23}$", message = "Broj kartice sme imati samo cifre!")
        String number,

        @NotBlank(message = "Unesite ime na kartici!")
        @Size(max = 100, message = "Najviše 100 znakova!")
        String holderName,

        @NotNull(message = "Unesite mesec isteka!")
        @Min(value = 1, message = "Mesec mora biti od 1 do 12!")
        @Max(value = 12, message = "Mesec mora biti od 1 do 12!")
        Integer expiryMonth,

        @NotNull(message = "Unesite godinu isteka!")
        @Min(value = 2000, message = "Neispravna godina!")
        @Max(value = 2100, message = "Neispravna godina!")
        Integer expiryYear,

        @NotBlank(message = "Unesite CVC!")
        @Pattern(regexp = "^[0-9]{3,4}$", message = "CVC ima 3 ili 4 cifre!")
        String cvc
) {
    // broj bez razmaka ("4111 1111 1111 1111" -> "4111111111111111")
    public String digits() { return number.replace(" ", ""); }

    // da broj kartice i CVC nikad ne zavrse u logu, ni slucajno
    @Override
    public String toString() { return "CardRequest[****]"; }
}
