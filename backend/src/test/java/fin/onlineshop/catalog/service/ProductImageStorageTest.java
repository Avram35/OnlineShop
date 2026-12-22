package fin.onlineshop.catalog.service;

import fin.onlineshop.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductImageStorageTest {

    private static final byte[] JPG = hex("FFD8FFE0");
    private static final byte[] PNG = hex("89504E470D0A1A0A");

    @TempDir
    Path uploads;

    private ProductImageStorage storage;

    @BeforeEach
    void create()
    {
        storage = new ProductImageStorage(uploads.toString());
    }

    @ParameterizedTest
    @CsvSource({
            "FFD8FF, jpg",
            "FFD8FFE000104A464946, jpg",
            "89504E470D0A1A0A, png",
            "89504E470D0A1A0A0000000D, png",
            "524946460000000057454250, webp",
            "52494646FFFFFFFF574542505650, webp"})
    void typeComesFromContent(String content, String type)
    {
        assertThat(ProductImageStorage.detect(hex(content))).contains(type);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "FFD8",
            "FFD800",
            "00FFD8FF",
            "89504E470D0A1A",
            "89504E470A1A0A0A",
            "5249464600000000574542",
            "524946460000000057415645",
            "474946383961",
            "255044462D312E37"})
    void otherContentIsNotAnImage(String content)
    {
        assertThat(ProductImageStorage.detect(hex(content))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"<svg xmlns='http://www.w3.org/2000/svg' onload='alert(1)'/>", "<html><script>alert(1)</script></html>", "<?php echo 1; ?>"})
    void textPretendingToBeImageIsRejected(String content)
    {
        MockMultipartFile file = new MockMultipartFile("file", "slika.jpg", "image/jpeg", content.getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> storage.save(file)).isInstanceOf(ApiException.class);
        assertThat(uploads).isEmptyDirectory();
    }

    @Test
    void clientNameAndTypeAreIgnored() throws Exception
    {
        String name = storage.save(new MockMultipartFile("file", "../../napad.html", "text/html", PNG));

        assertThat(name).matches("[0-9a-f-]{36}\\.png");
        assertThat(Files.readAllBytes(uploads.resolve("products").resolve(name))).isEqualTo(PNG);
        assertThat(storage.find(name)).hasValueSatisfying(image -> assertThat(image.type()).isEqualTo(MediaType.IMAGE_PNG));
    }

    @Test
    void sizeIsLimitedToTwoMegabytes()
    {
        byte[] largest = Arrays.copyOf(JPG, 2 * 1024 * 1024);
        assertThat(storage.save(new MockMultipartFile("file", largest))).endsWith(".jpg");
        assertThatThrownBy(() -> storage.save(new MockMultipartFile("file", Arrays.copyOf(JPG, largest.length + 1)))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> storage.save(new MockMultipartFile("file", new byte[0]))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> storage.save(null)).isInstanceOf(ApiException.class);
    }

    @Test
    void filesOutsideFolderCannotBeReadOrDeleted() throws Exception
    {
        Path secret = Files.writeString(uploads.resolve("tajna.png"), "tajna");
        Files.createDirectories(uploads.resolve("products"));
        Path stranger = Files.writeString(uploads.resolve("products").resolve("obican.png"), "x");

        for (String name : new String[] {"../tajna.png", "..\\tajna.png", secret.toString(), "obican.png", "", null})
        {
            assertThat(storage.find(name)).as("%s", name).isEmpty();
            storage.delete(name);
            storage.deleteByUrl(ProductImageStorage.URL_PREFIX + name);
        }
        assertThat(secret).exists();
        assertThat(stranger).exists();
    }

    @Test
    void onlyOurUrlDeletesFile()
    {
        String name = storage.save(new MockMultipartFile("file", JPG));

        storage.deleteByUrl("https://primer.rs/" + name);
        storage.deleteByUrl(null);
        assertThat(storage.find(name)).isPresent();

        storage.deleteByUrl(ProductImageStorage.URL_PREFIX + name);
        assertThat(storage.find(name)).isEmpty();
    }

    private static byte[] hex(String text)
    {
        return HexFormat.of().parseHex(text);
    }
}
