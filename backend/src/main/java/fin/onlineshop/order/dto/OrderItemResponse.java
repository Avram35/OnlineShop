package fin.onlineshop.order.dto;

import java.math.BigDecimal;

public record OrderItemResponse(String name, BigDecimal price, int quantity, BigDecimal amount) {
}
