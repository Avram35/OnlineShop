package fin.onlineshop.catalog;

import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Katalog nad probnim podacima (db/seed/V100): 19 proizvoda, 18 aktivnih, 9 kategorija.
// Svi zahtevi su bez prijave, jer je katalog javan.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CatalogControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void categoriesAreATree() throws Exception
    {
        mvc.perform(get("/api/catalog/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5))) // Telefoni, Laptopovi, Televizori, Audio, Oprema
                .andExpect(jsonPath("$[3].name").value("Audio"))
                .andExpect(jsonPath("$[3].children[*].name", contains("Slušalice", "Zvučnici")));
    }

    @Test
    void attributesAreGroupedByName() throws Exception
    {
        mvc.perform(get("/api/catalog/attributes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5))) // Boja, Dijagonala, Memorija, Povezivanje, RAM
                .andExpect(jsonPath("$[?(@.name == 'RAM')].values[*].value", contains("8 GB", "16 GB", "32 GB")));
    }

    // strana 2 po 12 vraca 6 aktivnih proizvoda
    @Test
    void secondPageHasSixActiveProducts() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("page", "1").param("size", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(6)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalItems").value(18))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    // neaktivan proizvod (USB-C kabl, id 19) se ne vidi ni u listi ni na svojoj stranici
    @Test
    void inactiveProductIsHidden() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("size", "50"))
                .andExpect(jsonPath("$.items[*].id", not(hasItem(19))));

        mvc.perform(get("/api/catalog/products/19"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Proizvod ne postoji!"));
    }

    // RAM 16 GB i (Crna ili Srebrna) vraca tri laptopa
    @Test
    void attributesAreAndBetweenNamesAndOrWithinName() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("attributeIds", "6,1,4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.items[*].name", contains("Dell Inspiron 15", "Lenovo IdeaPad Slim 3 15", "MacBook Air 13 M3")));
    }

    // Audio (4) = Slušalice (6) + Zvučnici (7)
    @Test
    void categoryIncludesSubcategories() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("categoryId", "4"))
                .andExpect(jsonPath("$.items[*].name", contains("JBL Flip 6", "JBL Tune 520BT", "Sony WH-1000XM5")));
    }

    @Test
    void searchPriceRangeAndSort() throws Exception
    {
        // pretraga ne zavisi od velikih/malih slova
        mvc.perform(get("/api/catalog/products").param("q", "IPHONE"))
                .andExpect(jsonPath("$.items[*].name", contains("iPhone 15 128 GB", "iPhone 15 256 GB")));

        // % je obican znak, ne dzoker
        mvc.perform(get("/api/catalog/products").param("q", "%"))
                .andExpect(jsonPath("$.totalItems").value(0));

        mvc.perform(get("/api/catalog/products").param("minPrice", "40000").param("maxPrice", "50000").param("sort", "price,asc"))
                .andExpect(jsonPath("$.items[*].id", contains(1, 13, 2)));       // TV 39990 ispada; 44990 dvaput -> po id-u

        mvc.perform(get("/api/catalog/products").param("sort", "price,desc"))
                .andExpect(jsonPath("$.items[0].name").value("MacBook Air 13 M3"));
    }

    // size=1000 vraca najvise 50
    @Test
    void pageSizeIsCappedAt50() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    void productDetailHasStockAndAttributes() throws Exception
    {
        mvc.perform(get("/api/catalog/products/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("iPhone 15 128 GB"))
                .andExpect(jsonPath("$.categoryId").value(1))
                .andExpect(jsonPath("$.available").value(6))
                .andExpect(jsonPath("$.attributes[*].name", contains("Boja", "Dijagonala", "Memorija")));

        // Sony 65" nema na stanju, ali se prikazuje
        mvc.perform(get("/api/catalog/products/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(0));

        mvc.perform(get("/api/catalog/products/99999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void badParametersAre400() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("sort", "description,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Neispravno sortiranje! Dozvoljeno: name, price, id."));

        mvc.perform(get("/api/catalog/products").param("minPrice", "50000").param("maxPrice", "1000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.minPrice").exists());

        mvc.perform(get("/api/catalog/products").param("minPrice", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.minPrice").value("Cena ne može biti negativna!"));

        mvc.perform(get("/api/catalog/products").param("categoryId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.categoryId").value("Neispravna vrednost!"));
    }

    @Test
    void unknownCategoryOrAttributeGivesEmptyPage() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("categoryId", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0));

        mvc.perform(get("/api/catalog/products").param("attributeIds", "6,999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    // svi proizvodi u listi imaju dostupnu kolicinu >= 0 (Quantity - Reserved iz Stock-a)
    @Test
    void listShowsAvailable() throws Exception
    {
        mvc.perform(get("/api/catalog/products").param("size", "50"))
                .andExpect(jsonPath("$.items[*].available", everyItem(org.hamcrest.Matchers.greaterThanOrEqualTo(0))));
    }
}
