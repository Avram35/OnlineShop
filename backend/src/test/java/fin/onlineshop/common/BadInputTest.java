package fin.onlineshop.common;

import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Pogresni podaci koje neko posalje curl-om: uvek 400 sa kratkom porukom, nikad 500.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BadInputTest {

    @Autowired
    MockMvc mvc;

    // ID u putanji nije broj (ranije 500 i stack trace u logu)
    @Test
    void nonNumericIdIs400() throws Exception
    {
        mvc.perform(get("/api/catalog/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Neispravan zahtev!"));
        mvc.perform(get("/api/catalog/products/99999999999999999999"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders/abc"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders/abc/payment").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"method\":\"CASH_ON_DELIVERY\"}"))
                .andExpect(status().isBadRequest());
    }

    // "quantity": 1.5 se ne pretvara tiho u 1
    @Test
    void decimalQuantityIs400() throws Exception
    {
        mvc.perform(post("/api/cart/items").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"productId\":14,\"quantity\":1.5}"))
                .andExpect(status().isBadRequest());
    }
}
