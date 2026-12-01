package fin.onlineshop.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// POST /api/cart/items  {"productId": 11, "quantity": 1}. Cena se ne salje, server je cita iz baze.
public record AddCartItemRequest(
        @NotNull(message = "Izaberite proizvod!")
        Long productId,

        @NotNull(message = "Unesite količinu!")
        @Min(value = 1, message = "Najmanje 1 komad!")
        @Max(value = 99, message = "Najviše 99 komada!")
        Integer quantity
) {
}
