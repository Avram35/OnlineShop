package fin.onlineshop.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateCartItemRequest(
        @NotNull(message = "Unesite količinu!")
        @Min(value = 1, message = "Najmanje 1 komad!")
        @Max(value = 99, message = "Najviše 99 komada!")
        Integer quantity
) {
}
