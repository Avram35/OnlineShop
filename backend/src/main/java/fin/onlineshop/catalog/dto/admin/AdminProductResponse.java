package fin.onlineshop.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

// Sve o proizvodu za admin formu; vraca se i posle dodavanja, izmene i (de)aktivacije.
public record AdminProductResponse(
        Long id,
        Integer categoryId,
        String name,
        String description,
        BigDecimal price,
        BigDecimal vatRate,
        String imageUrl,
        boolean active,
        int quantity,
        int reserved,
        int available,
        List<AttributeResponse> attributes
) {
}
