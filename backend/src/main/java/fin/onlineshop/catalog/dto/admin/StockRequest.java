package fin.onlineshop.catalog.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

// PUT /api/admin/stock/{productId}  {"quantity": 15}: ukupno komada u magacinu (zajedno sa rezervisanim)
public record StockRequest(
        @NotNull(message = "Unesite količinu!")
        @PositiveOrZero(message = "Količina ne može biti negativna!")
        @Max(value = 1_000_000, message = "Najviše 1.000.000!")
        Integer quantity
) {
}
