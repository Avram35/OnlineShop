package fin.onlineshop.order.dto;

import java.util.List;

// 409 {"message": "Nema dovoljno robe!", "unavailable": [...]}
public record UnavailableResponse(String message, List<UnavailableItem> unavailable) {
}
