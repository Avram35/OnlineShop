package fin.onlineshop.order;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import fin.onlineshop.mail.Email;
import fin.onlineshop.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(TestcontainersConfiguration.class)
class OrderEmailTest {

    private final String guestEmail = "gost-" + UUID.randomUUID() + "@test.rs";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    OrderService orderService;

    @Autowired
    ApplicationEvents events;

    private record Placed(long id, MockHttpSession session) { }

    private MvcResult send(String path, String body, MockHttpSession session, int expected) throws Exception
    {
        var request = post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(session == null ? request : request.session(session)).andExpect(status().is(expected)).andReturn();
    }

    private Placed order() throws Exception
    {
        var cookie = send("/api/cart/items", "{\"productId\":18,\"quantity\":1}", null, 200).getResponse().getCookie("CART_TOKEN");
        MvcResult created = mvc.perform(post("/api/orders").with(csrf()).cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientName\":\"Petar Petrović\",\"phone\":\"0641234567\",\"address\":\"Kneza Miloša 10\",\"email\":\"" + guestEmail + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return new Placed(((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue(), (MockHttpSession) created.getRequest().getSession(false));
    }

    private MockHttpSession moderator() throws Exception
    {
        String email = "moderator-" + UUID.randomUUID() + "@test.rs";
        send("/api/auth/register", "{\"firstName\":\"Mira\",\"lastName\":\"Mirić\",\"email\":\"" + email + "\",\"password\":\"dugackaLozinka1\"}", null, 201);
        jdbc.update("UPDATE UserAccount SET Role = 'MODERATOR' WHERE Email = ?", email);
        return (MockHttpSession) send("/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"dugackaLozinka1\"}", null, 200).getRequest().getSession(false);
    }

    private List<String> subjects()
    {
        return events.stream(Email.class).filter(e -> e.to().equals(guestEmail)).map(e -> e.subject().replaceFirst("Porudžbina \\S+ ", "")).toList();
    }

    @Test
    void buyerGetsEmailForEveryStep() throws Exception
    {
        MockHttpSession moderator = moderator();
        Placed order = order();
        assertThat(subjects()).isEmpty();

        send("/api/orders/" + order.id() + "/payment", "{\"method\":\"CASH_ON_DELIVERY\"}", order.session(), 200);
        send("/api/moderator/orders/" + order.id() + "/shipment", "{\"courier\":\"D Express\",\"trackingNumber\":\"DE1\"}", moderator, 200);
        send("/api/moderator/orders/" + order.id() + "/shipment", "{\"courier\":\"D Express\",\"trackingNumber\":\"DE1\"}", moderator, 409);
        send("/api/moderator/orders/" + order.id() + "/delivered", "{}", moderator, 200);
        send("/api/orders/" + order.id() + "/return", "{\"reason\":\"Ne odgovara mi\"}", order.session(), 201);
        long returnId = jdbc.queryForObject("SELECT Id FROM ReturnRequest WHERE CustomerOrderId = ?", Long.class, order.id());
        send("/api/moderator/returns/" + returnId + "/approve", "{}", moderator, 200);
        send("/api/moderator/returns/" + returnId + "/received", "{}", moderator, 200);

        assertThat(subjects()).containsExactly("je primljena", "je poslata", "je isporučena", "- povraćaj je odobren", "- povraćaj je završen");
    }

    @Test
    void cancelledAndExpiredOrders() throws Exception
    {
        Placed order = order();
        send("/api/orders/" + order.id() + "/cancel", "{}", order.session(), 200);
        assertThat(subjects()).containsExactly("je otkazana");

        Placed late = order();
        jdbc.update("UPDATE CustomerOrder SET ReservationExpiresAt = NOW() - INTERVAL 1 DAY WHERE Id = ?", late.id());
        orderService.cancelExpiredReservations();
        assertThat(events.stream(Email.class).map(Email::text).toList()).anyMatch(t -> t.contains("nije plaćena na vreme"));
        assertThat(subjects()).hasSize(2);
    }
}
