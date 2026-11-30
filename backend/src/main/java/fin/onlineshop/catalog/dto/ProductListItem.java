package fin.onlineshop.catalog.dto;

import java.math.BigDecimal;

public record ProductListItem(Long id, String name, BigDecimal price, String imageUrl, int available) {
}
