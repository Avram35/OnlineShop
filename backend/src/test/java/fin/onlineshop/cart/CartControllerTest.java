package fin.onlineshop.cart;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Korpa gosta i kupca i spajanje posle prijave nad probnim podacima.
// Svaki test ima svoje goste (kolacic) i svoje naloge, jer svi testovi dele istu bazu.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CartControllerTest {

    private static final String COOKIE = "CART_TOKEN";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body)
    {
        return request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String item(long productId, int quantity)
    {
        return "{\"productId\":" + productId + ",\"quantity\":" + quantity + "}";
    }

    // gost bez kolacica stavi proizvod u korpu; vraca kolacic koji je dobio
    private Cookie newGuestWith(long productId, int quantity) throws Exception
    {
        MvcResult result = mvc.perform(json(post("/api/cart/items"), item(productId, quantity)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie(COOKIE);
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private MockHttpSession registeredCustomer() throws Exception
    {
        String body = """
                {"firstName":"Ana","lastName":"Anić","email":"korpa-%s@test.rs","password":"dugackaLozinka1"}
                """.formatted(UUID.randomUUID());
        MvcResult result = mvc.perform(json(post("/api/auth/register"), body))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private static long firstItemId(MvcResult result) throws Exception
    {
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.items[0].id")).longValue();
    }

    @Test
    void emptyCartCreatesNothing() throws Exception
    {
        mvc.perform(get("/api/cart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.subtotal").value(0))
                .andExpect(jsonPath("$.shippingFee").value(0))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(cookie().doesNotExist(COOKIE));
    }

    // MVP 9: gost doda proizvode, zatvori pregledac, vrati se -> korpa je tu (kolacic vazi 30 dana)
    @Test
    void guestCartIsKeptByCookie() throws Exception
    {
        MvcResult first = mvc.perform(json(post("/api/cart/items"), item(14, 2)))     // JBL Tune 520BT, 5990
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productId").value(14))
                .andExpect(jsonPath("$.items[0].name").value("JBL Tune 520BT"))
                .andExpect(jsonPath("$.items[0].price").value(5990.0))
                .andExpect(jsonPath("$.items[0].amount").value(11980.0))
                .andExpect(jsonPath("$.subtotal").value(11980.0))
                .andExpect(jsonPath("$.shippingFee").value(490.0))
                .andExpect(jsonPath("$.total").value(12470.0))
                .andReturn();

        String setCookie = first.getResponse().getHeaders("Set-Cookie").stream()
                .filter(h -> h.startsWith(COOKIE + "=")).findFirst().orElseThrow();
        assertThat(setCookie).contains("HttpOnly", "SameSite=Lax", "Max-Age=2592000");
        Cookie cookie = first.getResponse().getCookie(COOKIE);

        assertThat("/api/cart/items").startsWith(cookie.getPath());
        assertThat("/api/orders").startsWith(cookie.getPath());

        mvc.perform(get("/api/cart").cookie(cookie))
                .andExpect(jsonPath("$.items[*].productId", contains(14)))
                .andExpect(jsonPath("$.items[0].quantity").value(2));

        // isti proizvod drugi put: uveca se kolicina, nema nove stavke (POR-01)
        mvc.perform(json(post("/api/cart/items"), item(14, 1)).cookie(cookie))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(3));

        // drugi posetilac (bez kolacica) ne vidi nista
        mvc.perform(get("/api/cart"))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    // POR-05: cena iz zahteva se ignorise, uvek se cita iz baze
    @Test
    void priceFromRequestIsIgnored() throws Exception
    {
        mvc.perform(json(post("/api/cart/items"), "{\"productId\":14,\"quantity\":1,\"price\":1,\"amount\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].price").value(5990.0))
                .andExpect(jsonPath("$.total").value(6480.0));
    }

    @Test
    void stockAndInputRules() throws Exception
    {
        // Sony 65" (12) nema na stanju
        mvc.perform(json(post("/api/cart/items"), item(12, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Proizvoda trenutno nema na stanju!"));

        // iPhone 15 128 GB (3): na stanju 6
        mvc.perform(json(post("/api/cart/items"), item(3, 7)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Na stanju je samo 6 kom.!"));

        Cookie cookie = newGuestWith(3, 6);
        mvc.perform(json(post("/api/cart/items"), item(3, 1)).cookie(cookie))
                .andExpect(status().isConflict());

        // neaktivan (19) i nepostojeci proizvod
        mvc.perform(json(post("/api/cart/items"), item(19, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Proizvod ne postoji!"));
        mvc.perform(json(post("/api/cart/items"), item(99999, 1)))
                .andExpect(status().isNotFound());

        // kolicina mora biti 1..99, proizvod obavezan
        mvc.perform(json(post("/api/cart/items"), item(14, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.quantity").value("Najmanje 1 komad!"));
        mvc.perform(json(post("/api/cart/items"), item(14, 100)))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/cart/items"), "{\"quantity\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.productId").exists());

        // bez CSRF tokena
        mvc.perform(post("/api/cart/items").contentType(MediaType.APPLICATION_JSON).content(item(14, 1)))
                .andExpect(status().isForbidden());
    }

    @Test
    void changeQuantityAndRemove() throws Exception
    {
        Cookie cookie = newGuestWith(14, 1);
        long itemId = firstItemId(mvc.perform(get("/api/cart").cookie(cookie)).andReturn());

        mvc.perform(json(patch("/api/cart/items/" + itemId), "{\"quantity\":3}").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.subtotal").value(17970.0));

        mvc.perform(delete("/api/cart/items/" + itemId).with(csrf()).cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0));

        mvc.perform(json(patch("/api/cart/items/" + itemId), "{\"quantity\":2}").cookie(cookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Stavka ne postoji u korpi!"));
    }

    // IDOR: niko ne moze da menja tudju stavku pogadjanjem ID-a; izgleda isto kao nepostojeca
    @Test
    void cannotTouchSomeoneElsesCart() throws Exception
    {
        Cookie victim = newGuestWith(14, 1);
        long victimItem = firstItemId(mvc.perform(get("/api/cart").cookie(victim)).andReturn());

        Cookie attacker = newGuestWith(16, 1);
        mvc.perform(json(patch("/api/cart/items/" + victimItem), "{\"quantity\":5}").cookie(attacker))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/cart/items/" + victimItem).with(csrf()).cookie(attacker))
                .andExpect(status().isNotFound());

        // ni gost bez korpe, ni prijavljen kupac
        mvc.perform(delete("/api/cart/items/" + victimItem).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/cart/items/" + victimItem).with(csrf()).session(registeredCustomer()))
                .andExpect(status().isNotFound());

        // korpa zrtve je netaknuta
        mvc.perform(get("/api/cart").cookie(victim))
                .andExpect(jsonPath("$.items[0].quantity").value(1));
    }

    // izmisljen token se ne prihvata: nema korpe, a pri dodavanju server daje svoj, novi token
    @Test
    void forgedCookieIsIgnored() throws Exception
    {
        Cookie forged = new Cookie(COOKIE, "A".repeat(43));
        mvc.perform(get("/api/cart").cookie(forged))
                .andExpect(jsonPath("$.items", hasSize(0)));

        MvcResult result = mvc.perform(json(post("/api/cart/items"), item(14, 1)).cookie(forged))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(result.getResponse().getCookie(COOKIE).getValue()).isNotEqualTo(forged.getValue());

        // smece u kolacicu
        mvc.perform(get("/api/cart").cookie(new Cookie(COOKIE, "' OR 1=1 --")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    // POR-03: posle prijave korpa gosta se spaja sa korpom naloga; isti proizvod -> kolicine se saberu
    @Test
    void guestCartMergesIntoAccountCart() throws Exception
    {
        MockHttpSession customer = registeredCustomer();
        mvc.perform(json(post("/api/cart/items"), item(14, 1)).session(customer))
                .andExpect(status().isOk())
                .andExpect(cookie().doesNotExist(COOKIE));                       // prijavljen kupac nema kolacic korpe

        Cookie guest = newGuestWith(14, 2);
        mvc.perform(json(post("/api/cart/items"), item(16, 1)).cookie(guest))
                .andExpect(jsonPath("$.items", hasSize(2)));

        // isti pregledac, sada prijavljen: salje i sesiju i kolacic gosta
        mvc.perform(get("/api/cart").session(customer).cookie(guest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].productId", contains(14, 16)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[1].quantity").value(1))
                .andExpect(cookie().maxAge(COOKIE, 0));                         // kolacic gosta se brise

        // stari kolacic vise ne vazi i nista se ne spaja drugi put
        mvc.perform(get("/api/cart").cookie(guest))
                .andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get("/api/cart").session(customer).cookie(guest))
                .andExpect(jsonPath("$.items[0].quantity").value(3));
    }

    // kupac jos nema korpu: korpa gosta postaje njegova
    @Test
    void guestCartBecomesAccountCart() throws Exception
    {
        Cookie guest = newGuestWith(16, 2);
        MockHttpSession customer = registeredCustomer();

        mvc.perform(get("/api/cart").session(customer).cookie(guest))
                .andExpect(jsonPath("$.items[*].productId", contains(16)))
                .andExpect(jsonPath("$.items[0].quantity").value(2));

        // i dalje je tu bez kolacica, jer pripada nalogu
        mvc.perform(get("/api/cart").session(customer))
                .andExpect(jsonPath("$.items[*].productId", contains(16)));
    }

    // zaliha je pala ispod kolicine u korpi: smanjivanje moze, povecavanje ne
    @Test
    void decreaseIsAllowedWhenStockDropped() throws Exception
    {
        Cookie cookie = newGuestWith(3, 5);
        long itemId = firstItemId(mvc.perform(get("/api/cart").cookie(cookie)).andReturn());
        try
        {
            jdbc.update("UPDATE Stock SET Quantity = 2 WHERE ProductId = 3");

            mvc.perform(get("/api/cart").cookie(cookie))
                    .andExpect(jsonPath("$.items[0].available").value(2));
            mvc.perform(json(patch("/api/cart/items/" + itemId), "{\"quantity\":4}").cookie(cookie))
                    .andExpect(status().isOk());
            mvc.perform(json(patch("/api/cart/items/" + itemId), "{\"quantity\":5}").cookie(cookie))
                    .andExpect(status().isConflict());
        }
        finally
        {
            jdbc.update("UPDATE Stock SET Quantity = 6 WHERE ProductId = 3");
        }
    }

    // KAT-06: deaktiviran proizvod ispada iz korpe
    @Test
    void deactivatedProductDropsOutOfCart() throws Exception
    {
        Cookie cookie = newGuestWith(15, 1);
        mvc.perform(json(post("/api/cart/items"), item(14, 1)).cookie(cookie));
        try
        {
            jdbc.update("UPDATE Product SET Active = FALSE WHERE Id = 15");

            mvc.perform(get("/api/cart").cookie(cookie))
                    .andExpect(jsonPath("$.items[*].productId", contains(14)))
                    .andExpect(jsonPath("$.subtotal").value(5990.0));
        }
        finally
        {
            jdbc.update("UPDATE Product SET Active = TRUE WHERE Id = 15");
        }
    }
}
