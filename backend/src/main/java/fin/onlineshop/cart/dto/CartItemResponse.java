package fin.onlineshop.cart.dto;

import java.math.BigDecimal;

// amount = price * quantity; price je trenutna cena iz kataloga
public record CartItemResponse(Long id, Long productId, String name, String imageUrl, BigDecimal price, int quantity, int available, BigDecimal amount) {
}
