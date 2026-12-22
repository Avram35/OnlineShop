package fin.onlineshop.order.entity;

import fin.onlineshop.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static fin.onlineshop.order.entity.OrderStatus.CANCELLED;
import static fin.onlineshop.order.entity.OrderStatus.CREATED;
import static fin.onlineshop.order.entity.OrderStatus.DELIVERED;
import static fin.onlineshop.order.entity.OrderStatus.PROCESSING;
import static fin.onlineshop.order.entity.OrderStatus.RETURNED;
import static fin.onlineshop.order.entity.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStatusTest {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            CREATED, Set.of(PROCESSING, CANCELLED),
            PROCESSING, Set.of(SHIPPED, CANCELLED),
            SHIPPED, Set.of(DELIVERED),
            DELIVERED, Set.of(RETURNED),
            CANCELLED, Set.of(),
            RETURNED, Set.of());

    @ParameterizedTest
    @EnumSource
    void onlyListedChangesAreAllowed(OrderStatus from)
    {
        Set<OrderStatus> allowed = Arrays.stream(OrderStatus.values()).filter(from::canChangeTo).collect(Collectors.toSet());
        assertThat(allowed).isEqualTo(ALLOWED.get(from));
    }

    @Test
    void allowedChangeIsWrittenToHistory()
    {
        CustomerOrder order = order();
        order.changeStatus(PROCESSING, null, "Plaćeno");

        assertThat(order.getStatus()).isEqualTo(PROCESSING);
        assertThat(order.getHistory()).singleElement().satisfies(change -> {
            assertThat(change.getFromStatus()).isEqualTo(CREATED);
            assertThat(change.getToStatus()).isEqualTo(PROCESSING);
        });
    }

    @Test
    void forbiddenChangeLeavesOrderUntouched()
    {
        CustomerOrder order = order();
        assertThatThrownBy(() -> order.changeStatus(DELIVERED, null, null)).isInstanceOf(ApiException.class).hasMessageContaining("CREATED -> DELIVERED");

        assertThat(order.getStatus()).isEqualTo(CREATED);
        assertThat(order.getHistory()).isEmpty();
    }

    private static CustomerOrder order()
    {
        return new CustomerOrder("PO-2026-22222222", null, "kupac@test.rs", "Ana Test", "0641234567", "Ulica 1", LocalDateTime.now());
    }
}
