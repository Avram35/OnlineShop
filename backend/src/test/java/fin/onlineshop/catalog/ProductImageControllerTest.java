package fin.onlineshop.catalog;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Slike proizvoda: upload, zamena, brisanje, javni prikaz i sve sto mora biti odbijeno.
// Bez @Transactional: stari fajl se brise tek posle commit-a, pa test mora da vidi pravi commit.
// Koristi probni proizvod 3 i pre i posle svakog testa mu stavlja sliku na NULL.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProductImageControllerTest {

    private static final RequestPostProcessor ADMIN = user("admin@test.rs").roles("ADMIN");
    private static final RequestPostProcessor CUSTOMER = user("kupac@test.rs").roles("CUSTOMER");
    private static final String URL = "^/api/catalog/images/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.";

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 30, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Value("${shop.upload-dir}")
    String uploadDir;

    // proizvod 3 ima probnu sliku iz V101; testovi krecu od proizvoda bez slike
    @BeforeEach
    @AfterEach
    void reset()
    {
        jdbc.update("UPDATE Product SET ImageUrl = NULL WHERE Id = 3");
    }

    private static MockMultipartHttpServletRequestBuilder upload(long productId, String fileName, String contentType, byte[] bytes)
    {
        return multipart("/api/admin/products/" + productId + "/image")
                .file(new MockMultipartFile("file", fileName, contentType, bytes))
                .with(csrf());
    }

    private Path file(String imageUrl)
    {
        return Path.of(uploadDir, "products", imageUrl.substring(imageUrl.lastIndexOf('/') + 1));
    }

    private long fileCount() throws Exception
    {
        Path dir = Path.of(uploadDir, "products");
        if (!Files.isDirectory(dir))
        {
            return 0;
        }
        try (Stream<Path> files = Files.list(dir))
        {
            return files.count();
        }
    }

    @Test
    void uploadReplaceAndDelete() throws Exception
    {
        // PNG: fajl na disku, u bazi putanja, slika javno dostupna
        String body = mvc.perform(upload(3, "telefon.png", "image/png", PNG).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.imageUrl", matchesPattern(URL + "png$")))
                .andReturn().getResponse().getContentAsString();
        String pngUrl = JsonPath.read(body, "$.imageUrl");
        assertThat(file(pngUrl)).exists();
        assertThat(jdbc.queryForObject("SELECT ImageUrl FROM Product WHERE Id = 3", String.class)).isEqualTo(pngUrl);

        mvc.perform(get(pngUrl))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", containsString("max-age=31536000")));
        mvc.perform(get("/api/catalog/products/3"))
                .andExpect(jsonPath("$.imageUrl").value(pngUrl));

        // izmena proizvoda ne dira sliku, ni kad neko posalje imageUrl
        // (isti podaci kao pre, da ostali testovi vide isti proizvod 3)
        Map<String, Object> p = jdbc.queryForMap("SELECT CategoryId, Name, Description, Price, VatRate FROM Product WHERE Id = 3");
        String attributes = String.join(",", jdbc.queryForList("SELECT AttributeId FROM ProductAttribute WHERE ProductId = 3", String.class));
        mvc.perform(put("/api/admin/products/3").with(csrf()).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":" + p.get("CategoryId") + ",\"name\":\"" + p.get("Name") + "\",\"description\":\"" + p.get("Description")
                                + "\",\"price\":" + p.get("Price") + ",\"vatRate\":" + p.get("VatRate") + ",\"attributeIds\":[" + attributes + "]"
                                + ",\"imageUrl\":\"https://zlo.example/x.svg\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value(pngUrl));

        // zamena (JPG poslat kao .png sa pogresnim tipom: tip se cita iz sadrzaja) -> stari fajl obrisan
        body = mvc.perform(upload(3, "slika.png", "image/png", JPG).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl", matchesPattern(URL + "jpg$")))
                .andReturn().getResponse().getContentAsString();
        String jpgUrl = JsonPath.read(body, "$.imageUrl");
        assertThat(file(jpgUrl)).exists();
        assertThat(file(pngUrl)).doesNotExist();
        mvc.perform(get(pngUrl)).andExpect(status().isNotFound());
        mvc.perform(get(jpgUrl)).andExpect(content().contentType("image/jpeg"));

        // WebP
        body = mvc.perform(upload(3, "slika.webp", "image/webp", WEBP).with(ADMIN))
                .andExpect(jsonPath("$.imageUrl", matchesPattern(URL + "webp$")))
                .andReturn().getResponse().getContentAsString();
        String webpUrl = JsonPath.read(body, "$.imageUrl");
        assertThat(file(jpgUrl)).doesNotExist();

        // brisanje
        mvc.perform(delete("/api/admin/products/3/image").with(csrf()).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").doesNotExist());
        assertThat(file(webpUrl)).doesNotExist();
        mvc.perform(get(webpUrl)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/admin/products/3/image").with(csrf()).with(ADMIN))
                .andExpect(status().isOk());
    }

    @Test
    void badFilesAreRejected() throws Exception
    {
        long before = fileCount();

        // bez fajla
        mvc.perform(multipart("/api/admin/products/3/image").with(csrf()).with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.file").value("Izaberite sliku!"));
        mvc.perform(upload(3, "prazno.png", "image/png", new byte[0]).with(ADMIN))
                .andExpect(jsonPath("$.fields.file").value("Izaberite sliku!"));

        // SVG, HTML i GIF, i kad se predstave kao PNG
        String[] bad = {"<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>", "<html><script>alert(1)</script></html>", "GIF89a......"};
        for (String content : bad)
        {
            mvc.perform(upload(3, "slika.png", "image/png", content.getBytes()).with(ADMIN))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields.file").value("Dozvoljene su samo JPG, PNG i WebP slike!"));
        }

        // vise od 2 MB
        byte[] big = Arrays.copyOf(JPG, 2 * 1024 * 1024 + 1);
        mvc.perform(upload(3, "velika.jpg", "image/jpeg", big).with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.file").value("Slika može imati najviše 2 MB!"));

        // nepostojeci proizvod
        mvc.perform(upload(99999999, "slika.png", "image/png", PNG).with(ADMIN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Proizvod ne postoji!"));
        mvc.perform(delete("/api/admin/products/99999999/image").with(csrf()).with(ADMIN))
                .andExpect(status().isNotFound());

        // samo admin, i samo sa CSRF tokenom
        mvc.perform(upload(3, "slika.png", "image/png", PNG).with(CUSTOMER))
                .andExpect(status().isForbidden());
        mvc.perform(upload(3, "slika.png", "image/png", PNG))
                .andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/admin/products/3/image").file(new MockMultipartFile("file", "slika.png", "image/png", PNG)).with(ADMIN))
                .andExpect(status().isForbidden());

        // nista nije upisano ni na disk ni u bazu
        assertThat(fileCount()).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT ImageUrl FROM Product WHERE Id = 3", String.class)).isNull();
    }

    // javno se daju samo nasa UUID imena; sve ostalo (i pokusaj izlaska iz foldera) je 404
    @Test
    void onlyOurFileNamesAreServed() throws Exception
    {
        String[] names = {"slika.jpg", "application.yaml", "00000000-0000-0000-0000-000000000000.jpg", "00000000-0000-0000-0000-000000000000.svg", "..%2Fapplication.yaml"};
        for (String name : names)
        {
            int status = mvc.perform(get("/api/catalog/images/" + name)).andReturn().getResponse().getStatus();
            assertThat(status).as(name).isIn(400, 404);
        }
    }
}
