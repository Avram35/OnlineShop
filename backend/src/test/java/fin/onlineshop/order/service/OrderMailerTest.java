package fin.onlineshop.order.service;

import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.mail.Email;
import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class OrderMailerTest {

    private final List<Object> sent = new ArrayList<>();
    private final OrderMailer mailer = new OrderMailer(sent::add, "https://shop.example.com/", 14);

    private static CustomerOrder order(UserAccount account)
    {
        CustomerOrder order = new CustomerOrder("PO-2026-ABCD2345", account, "kupac@example.com", "Petar http://zlonameran.example", "0641234567", "Tajna ulica 5", LocalDateTime.now());
        order.addItem(new OrderItem(order, 1L, "Telefon", new BigDecimal("61745.00"), new BigDecimal("20"), 2));
        order.setAmounts(new BigDecimal("123490.00"), new BigDecimal("490.00"));
        return order;
    }

    private Email last()
    {
        return (Email) sent.getLast();
    }

    @Test
    void confirmationHasItemsAndTotal()
    {
        mailer.confirmed(order(null), true);
        assertThat(last().to()).isEqualTo("kupac@example.com");
        assertThat(last().subject()).isEqualTo("Porudžbina PO-2026-ABCD2345 je primljena");
        assertThat(last().text()).contains("2 x Telefon: 123.490,00 RSD", "Dostava: 490,00 RSD", "Ukupno: 123.980,00 RSD", "Plaćate kuriru", "https://shop.example.com/pracenje");

        mailer.confirmed(order(mock(UserAccount.class)), false);
        assertThat(last().text()).contains("plaćena karticom", "https://shop.example.com/moje-porudzbine").doesNotContain("/pracenje");
    }

    @Test
    void noEmailCarriesTextTypedByBuyer()
    {
        CustomerOrder order = order(null);
        mailer.confirmed(order, true);
        mailer.shipped(order, "D Express", "DE123");
        mailer.delivered(order);
        mailer.cancelled(order);
        mailer.expired(order);
        mailer.returnApproved(order);
        mailer.returnRejected(order);
        mailer.returned(order, new BigDecimal("123980.00"));

        mailer.cancelledByShop(order, "Nema robe", BigDecimal.ZERO);
        assertThat(last().text()).contains("Razlog: Nema robe").doesNotContain("Vraćen iznos");
        mailer.cancelledByShop(order, "Nema robe", new BigDecimal("123980.00"));

        assertThat(sent).hasSize(10).allSatisfy(e ->
                assertThat(((Email) e).text()).contains("PO-2026-ABCD2345").doesNotContain("zlonameran", "Tajna ulica", "0641234567"));
        assertThat(((Email) sent.get(1)).text()).contains("Kurir: D Express", "Broj za praćenje: DE123");
        assertThat(last().text()).contains("Vraćen iznos: 123.980,00 RSD");
    }
}
