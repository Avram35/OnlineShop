package fin.onlineshop.catalog.dto;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

// Filteri iz URL-a: /api/catalog/products?q=&categoryId=&minPrice=&maxPrice=&attributeIds=6,1,4
// Sve je opciono; sta nije poslato, ne filtrira.
public record ProductFilter(
        @Size(max = 100, message = "Najviše 100 znakova!")
        String q,

        Integer categoryId,

        @PositiveOrZero(message = "Cena ne može biti negativna!")
        BigDecimal minPrice,

        @PositiveOrZero(message = "Cena ne može biti negativna!")
        BigDecimal maxPrice,

        @Size(max = 50, message = "Previše karakteristika!")
        List<Integer> attributeIds
) {
}
