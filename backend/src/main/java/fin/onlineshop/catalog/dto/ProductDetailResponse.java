package fin.onlineshop.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

// Stranica proizvoda: sve iz liste + kategorija, opis i karakteristike.
public record ProductDetailResponse(
        Long id,
        Integer categoryId,
        String name,
        String description,
        BigDecimal price,
        String imageUrl,
        int available,
        List<AttributeResponse> attributes
) {
}
