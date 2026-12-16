package fin.onlineshop.catalog.service;

import fin.onlineshop.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

// Slike proizvoda na disku (shop.upload-dir/products); u bazi je samo putanja URL_PREFIX + ime.
// Tip se odredjuje iz sadrzaja fajla (magic bytes), nikad iz imena ili Content-Type koje je poslao klijent.
// Ime je uvek nov UUID, pa korisnik ne moze da izabere putanju (path traversal) ni da prepise tudji fajl.
@Component
public class ProductImageStorage {

    public static final String URL_PREFIX = "/api/catalog/images/";
    public static final long MAX_BYTES = 2L * 1024 * 1024;

    // samo imena koja smo mi napravili: UUID + nasa ekstenzija
    private static final Pattern NAME = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)$");

    private static final Map<String, MediaType> TYPES = Map.of(
            "jpg", MediaType.IMAGE_JPEG,
            "png", MediaType.IMAGE_PNG,
            "webp", MediaType.parseMediaType("image/webp"));

    private final Path dir;

    public ProductImageStorage(@Value("${shop.upload-dir}") String uploadDir)
    {
        this.dir = Path.of(uploadDir, "products").toAbsolutePath().normalize();
    }

    public record StoredImage(String name, Path path, MediaType type) { }

    // proveri i upisi; vraca ime novog fajla
    public String save(MultipartFile file)
    {
        if (file == null || file.isEmpty())
        {
            throw badFile("Izaberite sliku!");
        }
        if (file.getSize() > MAX_BYTES)
        {
            throw badFile("Slika može imati najviše 2 MB!");
        }
        byte[] bytes;
        try
        {
            bytes = file.getBytes();
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
        String extension = detect(bytes).orElseThrow(() -> badFile("Dozvoljene su samo JPG, PNG i WebP slike!"));

        String name = UUID.randomUUID() + "." + extension;
        try
        {
            Files.createDirectories(dir);
            Files.write(dir.resolve(name), bytes, StandardOpenOption.CREATE_NEW);
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
        return name;
    }

    // probne slike (dev profil): upise fajl pod datim imenom samo ako ga jos nema; vraca true ako je upisan
    public boolean copyIfMissing(String name, InputStream content) throws IOException
    {
        if (!NAME.matcher(name).matches())
        {
            throw new IllegalArgumentException("Neispravno ime slike: " + name);
        }
        Path target = dir.resolve(name);
        if (Files.exists(target))
        {
            return false;
        }
        Files.createDirectories(dir);
        Files.copy(content, target);
        return true;
    }

    // za javni GET: samo nase ime i samo postojeci fajl
    public Optional<StoredImage> find(String name)
    {
        if (name == null || !NAME.matcher(name).matches())
        {
            return Optional.empty();
        }
        Path path = dir.resolve(name);
        if (!Files.isRegularFile(path))
        {
            return Optional.empty();
        }
        return Optional.of(new StoredImage(name, path, TYPES.get(name.substring(name.lastIndexOf('.') + 1))));
    }

    // brise fajl iz imageUrl-a; spoljne adrese i stare putanje se ne diraju
    public void deleteByUrl(String imageUrl)
    {
        if (imageUrl == null || !imageUrl.startsWith(URL_PREFIX))
        {
            return;
        }
        delete(imageUrl.substring(URL_PREFIX.length()));
    }

    public void delete(String name)
    {
        if (name == null || !NAME.matcher(name).matches())
        {
            return;
        }
        try
        {
            Files.deleteIfExists(dir.resolve(name));
        }
        catch (IOException e)
        {
            // fajl koji ostane na disku ne smeta korisniku; ne obaramo zahtev zbog njega
        }
    }

    // JPG: FF D8 FF; PNG: 89 50 4E 47 0D 0A 1A 0A; WebP: "RIFF" ???? "WEBP"
    static Optional<String> detect(byte[] b)
    {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF)
        {
            return Optional.of("jpg");
        }
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
        if (b.length >= 8 && Arrays.equals(b, 0, 8, png, 0, 8))
        {
            return Optional.of("png");
        }
        if (b.length >= 12 && Arrays.equals(b, 0, 4, "RIFF".getBytes(), 0, 4) && Arrays.equals(b, 8, 12, "WEBP".getBytes(), 0, 4))
        {
            return Optional.of("webp");
        }
        return Optional.empty();
    }

    private static ApiException badFile(String message)
    {
        return new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("file", message));
    }
}
