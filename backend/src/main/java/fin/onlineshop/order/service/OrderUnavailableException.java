package fin.onlineshop.order.service;

import fin.onlineshop.order.dto.UnavailableItem;

import java.util.List;

// Neke robe nema dovoljno. Bacanje ponistava celu transakciju: nista se ne upisuje i nista ne ostaje rezervisano.
// OrderController ga pretvara u 409 {message, unavailable}.
public class OrderUnavailableException extends RuntimeException {

    private final List<UnavailableItem> unavailable;

    public OrderUnavailableException(List<UnavailableItem> unavailable)
    {
        super("Nema dovoljno robe!");
        this.unavailable = unavailable;
    }

    public List<UnavailableItem> getUnavailable() { return unavailable; }
}
