package fin.onlineshop.catalog.dto.admin;

import java.math.BigDecimal;

// Jedan red u admin listi: vidi se i da li je aktivan i koliko ima na stanju.
public record AdminProductListItem(Long id, String name, Integer categoryId, BigDecimal price, boolean active, int quantity, int reserved, int available) {
}
