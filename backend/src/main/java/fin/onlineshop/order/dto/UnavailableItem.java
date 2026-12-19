package fin.onlineshop.order.dto;

// jedna stavka koje nema dovoljno (409 pri potvrdi kupovine)
public record UnavailableItem(Long productId, String name, int available) {
}
