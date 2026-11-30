package fin.onlineshop.order.entity;

import java.util.Set;

// Statusi porudzbine i dozvoljeni prelazi na jednom mestu, pa ne mogu da se zaobidju iz drugog dela koda.
// CANCELLED i RETURNED su zavrsni.
public enum OrderStatus {
    CREATED,     // potvrdjena, roba rezervisana, ceka placanje (30 min)
    PROCESSING,  // placeno ili izabrano pouzece
    SHIPPED,     // moderator uneo posiljku, roba skinuta sa zalihe
    DELIVERED,
    CANCELLED,
    RETURNED;

    public boolean canChangeTo(OrderStatus next)
    {
        Set<OrderStatus> allowed = switch (this)
        {
            case CREATED -> Set.of(PROCESSING, CANCELLED);
            case PROCESSING -> Set.of(SHIPPED);
            case SHIPPED -> Set.of(DELIVERED);
            case DELIVERED -> Set.of(RETURNED);
            case CANCELLED, RETURNED -> Set.of();
        };
        return allowed.contains(next);
    }
}
