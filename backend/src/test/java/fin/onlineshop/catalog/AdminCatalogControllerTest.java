package fin.onlineshop.catalog;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Admin katalog nad probnim podacima.
// @Transactional: posle svakog testa sve se vraca (rollback), pa CatalogControllerTest i dalje vidi 18 aktivnih proizvoda.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminCatalogControllerTest {

    private static final RequestPostProcessor ADMIN = user("admin@test.rs").roles("ADMIN");
    private static final RequestPostProcessor CUSTOMER = user("kupac@test.rs").roles("CUSTOMER");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body)
    {
        return request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // Laptopovi (2), RAM 16 GB (6) i Srebrna (4)
    private static final String NEW_LAPTOP = """
            {"categoryId":2,"name":"  ASUS Vivobook 15  ","description":"Test laptop","price":64990.00,
             "imageUrl":"/images/asus.jpg","attributeIds":[6,4]}
            """;

    private long createLaptop() throws Exception
    {
        String body = mvc.perform(json(post("/api/admin/products"), NEW_LAPTOP).with(ADMIN))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void onlyAdminCanManageCatalog() throws Exception
    {
        // niko nije prijavljen
        mvc.perform(json(post("/api/admin/products"), NEW_LAPTOP))
                .andExpect(status().isUnauthorized());

        // kupac (Kupac na /api/admin/... dobija 403)
        mvc.perform(json(post("/api/admin/products"), NEW_LAPTOP).with(CUSTOMER))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Nemate pravo pristupa!"));
        mvc.perform(get("/api/admin/products").with(CUSTOMER))
                .andExpect(status().isForbidden());

        // admin bez CSRF tokena
        mvc.perform(post("/api/admin/products").with(ADMIN).contentType(MediaType.APPLICATION_JSON).content(NEW_LAPTOP))
                .andExpect(status().isForbidden());
    }

    @Test
    void createdProductAppearsInPublicCatalog() throws Exception
    {
        long id = createLaptop();

        // naziv bez razmaka, PDV 20 kad nije poslat, 0 na stanju
        mvc.perform(get("/api/admin/products/" + id).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("ASUS Vivobook 15"))
                .andExpect(jsonPath("$.vatRate").value(20.0))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.quantity").value(0))
                .andExpect(jsonPath("$.imageUrl").doesNotExist())         // poslat imageUrl se ignorise, slika ide kroz upload
                .andExpect(jsonPath("$.attributes[*].value", contains("Srebrna", "16 GB")));

        mvc.perform(get("/api/catalog/products/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(0));

        // filter RAM 16 GB i (Crna ili Srebrna) sada nalazi 4 laptopa umesto 3
        mvc.perform(get("/api/catalog/products").param("attributeIds", "6,1,4"))
                .andExpect(jsonPath("$.totalItems").value(4));
    }

    @Test
    void updateReplacesFieldsAndAttributes() throws Exception
    {
        // iPhone 15 128 GB (3): nova cena, samo jedna karakteristika
        mvc.perform(json(put("/api/admin/products/3"), """
                        {"categoryId":1,"name":"iPhone 15 128 GB","price":79990,"vatRate":20,"attributeIds":[1]}
                        """).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(79990))
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.attributes[*].value", contains("Crna")));

        mvc.perform(get("/api/catalog/products/3"))
                .andExpect(jsonPath("$.price").value(79990))
                .andExpect(jsonPath("$.attributes[*].name", contains("Boja")));

        mvc.perform(json(put("/api/admin/products/99999"), NEW_LAPTOP).with(ADMIN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Proizvod ne postoji!"));
    }

    @Test
    void invalidProductIs400() throws Exception
    {
        mvc.perform(json(post("/api/admin/products"), """
                        {"categoryId":2,"name":"   ","price":-1,"vatRate":120,"imageUrl":"javascript:alert(1)"}
                        """).with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").value("Unesite naziv!"))
                .andExpect(jsonPath("$.fields.price").value("Cena ne može biti negativna!"))
                .andExpect(jsonPath("$.fields.vatRate").exists())
                .andExpect(jsonPath("$.fields.imageUrl").doesNotExist());      // imageUrl se vise ne prima (slika ide kroz upload)

        mvc.perform(json(post("/api/admin/products"), """
                        {"categoryId":999,"name":"X","price":1}
                        """).with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.categoryId").value("Kategorija ne postoji!"));

        mvc.perform(json(post("/api/admin/products"), """
                        {"categoryId":2,"name":"X","price":1,"attributeIds":[6,999]}
                        """).with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.attributeIds").value("Karakteristika ne postoji!"));
    }

    // KAT-06: deaktiviran proizvod nestaje iz javnog kataloga, admin ga i dalje vidi
    @Test
    void deactivateInsteadOfDelete() throws Exception
    {
        mvc.perform(json(patch("/api/admin/products/3/active"), "{\"active\":false}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/catalog/products/3"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/catalog/products").param("size", "50"))
                .andExpect(jsonPath("$.totalItems").value(17));

        mvc.perform(get("/api/admin/products").param("active", "false").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", contains(19, 3)))          // najnoviji prvi (id,desc)
                .andExpect(jsonPath("$.items[*].active", everyItem(org.hamcrest.Matchers.is(false))));

        mvc.perform(json(patch("/api/admin/products/3/active"), "{\"active\":true}").with(ADMIN))
                .andExpect(jsonPath("$.active").value(true));
        mvc.perform(get("/api/catalog/products/3"))
                .andExpect(status().isOk());

        mvc.perform(json(patch("/api/admin/products/3/active"), "{}").with(ADMIN))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminListSeesEverythingAndFilters() throws Exception
    {
        mvc.perform(get("/api/admin/products").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(19))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items[0].id").value(19));

        mvc.perform(get("/api/admin/products").param("q", "kabl").with(ADMIN))
                .andExpect(jsonPath("$.items[*].name", contains("USB-C kabl 2 m")))
                .andExpect(jsonPath("$.items[0].active").value(false));

        mvc.perform(get("/api/admin/products").param("categoryId", "3").param("sort", "price,asc").with(ADMIN))
                .andExpect(jsonPath("$.items[*].categoryId", everyItem(org.hamcrest.Matchers.is(3))));

        mvc.perform(get("/api/admin/products").param("sort", "description").with(ADMIN))
                .andExpect(status().isBadRequest());
    }

    @Test
    void stockCannotGoBelowReserved() throws Exception
    {
        mvc.perform(json(put("/api/admin/stock/12"), "{\"quantity\":15}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(15))
                .andExpect(jsonPath("$.available").value(15));

        mvc.perform(get("/api/catalog/products/12"))
                .andExpect(jsonPath("$.available").value(15));

        // kao da je neko upravo rezervisao 4 komada u porudzbini
        jdbc.update("UPDATE Stock SET Reserved = 4 WHERE ProductId = 12");

        mvc.perform(json(put("/api/admin/stock/12"), "{\"quantity\":3}").with(ADMIN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Količina ne može biti manja od rezervisane (4)!"));

        mvc.perform(json(put("/api/admin/stock/12"), "{\"quantity\":4}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(0));

        mvc.perform(json(put("/api/admin/stock/12"), "{\"quantity\":-1}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.quantity").value("Količina ne može biti negativna!"));

        mvc.perform(json(put("/api/admin/stock/99999"), "{\"quantity\":1}").with(ADMIN))
                .andExpect(status().isNotFound());
    }

    @Test
    void categoriesCreateMoveAndNoCycle() throws Exception
    {
        // nova podkategorija Audio-a
        mvc.perform(json(post("/api/admin/categories"), "{\"name\":\"Soundbar\",\"parentId\":4}").with(ADMIN))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentId").value(4));

        mvc.perform(get("/api/catalog/categories"))
                .andExpect(jsonPath("$[3].children[*].name", contains("Slušalice", "Zvučnici", "Soundbar")));

        // Zvučnici (7) iz Audio u Opremu (5)
        mvc.perform(json(put("/api/admin/categories/7"), "{\"name\":\"Zvučnici\",\"parentId\":5}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").value(5));

        // Audio (4) ne moze ispod svoje podkategorije Slušalice (6), ni ispod sebe
        mvc.perform(json(put("/api/admin/categories/4"), "{\"name\":\"Audio\",\"parentId\":6}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.parentId").value("Kategorija ne može biti u sopstvenoj podkategoriji!"));
        mvc.perform(json(put("/api/admin/categories/4"), "{\"name\":\"Audio\",\"parentId\":4}").with(ADMIN))
                .andExpect(status().isBadRequest());

        mvc.perform(json(post("/api/admin/categories"), "{\"name\":\"X\",\"parentId\":999}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.parentId").value("Kategorija ne postoji!"));
        mvc.perform(json(put("/api/admin/categories/999"), "{\"name\":\"X\"}").with(ADMIN))
                .andExpect(status().isNotFound());
    }

    @Test
    void attributesCreateRenameAndNoDuplicates() throws Exception
    {
        mvc.perform(json(post("/api/admin/attributes"), "{\"name\":\"RAM\",\"value\":\"64 GB\"}").with(ADMIN))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.value").value("64 GB"));

        mvc.perform(get("/api/catalog/attributes"))
                .andExpect(jsonPath("$[?(@.name == 'RAM')].values[*].value", hasItem("64 GB")));

        // isto vec postoji (i kad se razlikuju samo velika/mala slova)
        mvc.perform(json(post("/api/admin/attributes"), "{\"name\":\"RAM\",\"value\":\"16 GB\"}").with(ADMIN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Karakteristika već postoji!"));
        mvc.perform(json(post("/api/admin/attributes"), "{\"name\":\"ram\",\"value\":\"16 gb\"}").with(ADMIN))
                .andExpect(status().isConflict());

        // Plava (3) -> Teget; ne sme u nesto sto vec postoji (Crna)
        mvc.perform(json(put("/api/admin/attributes/3"), "{\"name\":\"Boja\",\"value\":\"Teget\"}").with(ADMIN))
                .andExpect(status().isOk());
        mvc.perform(get("/api/catalog/attributes"))
                .andExpect(jsonPath("$[?(@.name == 'Boja')].values[*].value", not(hasItem("Plava"))));
        mvc.perform(json(put("/api/admin/attributes/3"), "{\"name\":\"Boja\",\"value\":\"Crna\"}").with(ADMIN))
                .andExpect(status().isConflict());

        mvc.perform(json(post("/api/admin/attributes"), "{\"name\":\"\",\"value\":\"\"}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").exists())
                .andExpect(jsonPath("$.fields.value").exists());
    }
}
