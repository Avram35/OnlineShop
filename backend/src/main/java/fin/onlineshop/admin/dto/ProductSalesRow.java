package fin.onlineshop.admin.dto;

import java.math.BigDecimal;

// Najprodavaniji proizvodi. revenue = zbir cena sa PDV-om * kolicina, bez postarine.
public record ProductSalesRow(Long productId, String name, long quantity, BigDecimal revenue) {
}
