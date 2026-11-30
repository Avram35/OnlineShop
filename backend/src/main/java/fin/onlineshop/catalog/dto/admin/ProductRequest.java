package fin.onlineshop.catalog.dto.admin;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

// Telo za POST i PUT /api/admin/products. PUT menja sve odjednom (i karakteristike).
// Zalihe se ne menjaju ovde nego preko PUT /api/admin/stock/{productId}.
public record ProductRequest(
        @NotNull(message = "Izaberite kategoriju!")
        Integer categoryId,

        @NotBlank(message = "Unesite naziv!")
        @Size(max = 200, message = "Najviše 200 znakova!")
        String name,

        @Size(max = 5000, message = "Najviše 5000 znakova!")
        String description,

        // sa PDV-om; kolona je DECIMAL(12,2)
        @NotNull(message = "Unesite cenu!")
        @PositiveOrZero(message = "Cena ne može biti negativna!")
        @Digits(integer = 10, fraction = 2, message = "Najviše 10 cifara i 2 decimale!")
        BigDecimal price,

        // nije poslato = 20 (opsta stopa PDV-a)
        @DecimalMin(value = "0", message = "PDV mora biti od 0 do 100!")
        @DecimalMax(value = "100", message = "PDV mora biti od 0 do 100!")
        @Digits(integer = 3, fraction = 2, message = "Najviše 2 decimale!")
        BigDecimal vatRate,

        // samo http(s) ili putanja na nasem serveru, da se ne podmetne javascript: adresa
        @Size(max = 500, message = "Najviše 500 znakova!")
        @Pattern(regexp = "^(https?://|/).*", message = "Adresa slike mora početi sa http://, https:// ili /!")
        String imageUrl,

        @Size(max = 50, message = "Previše karakteristika!")
        List<@NotNull Integer> attributeIds
) {
}
