package fin.onlineshop.order.entity;

import java.util.Set;

public enum OrderStatus {
    CREATED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    RETURNED;

    public boolean canChangeTo(OrderStatus next)
    {
        Set<OrderStatus> allowed = switch (this)
        {
            case CREATED -> Set.of(PROCESSING, CANCELLED);
            case PROCESSING -> Set.of(SHIPPED, CANCELLED);
            case SHIPPED -> Set.of(DELIVERED);
            case DELIVERED -> Set.of(RETURNED);
            case CANCELLED, RETURNED -> Set.of();
        };
        return allowed.contains(next);
    }
}
