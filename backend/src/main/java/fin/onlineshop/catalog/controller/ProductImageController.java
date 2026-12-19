package fin.onlineshop.catalog.controller;

import fin.onlineshop.catalog.service.ProductImageStorage;
import fin.onlineshop.common.ApiException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

// Javne slike proizvoda (SecurityConfig: GET /api/catalog/** bez prijave).
// Tip odredjujemo mi iz ekstenzije koju smo sami dali; nosniff (Spring Security) brani da pregledac pogadja tip.
@RestController
public class ProductImageController {

    private final ProductImageStorage storage;

    public ProductImageController(ProductImageStorage storage)
    {
        this.storage = storage;
    }

    // ime se nikad ne menja (nova slika = novi UUID), pa pregledac sme dugo da je cuva
    @GetMapping("/api/catalog/images/{name}")
    public ResponseEntity<Resource> image(@PathVariable String name)
    {
        ProductImageStorage.StoredImage image = storage.find(name)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Slika ne postoji!"));
        return ResponseEntity.ok()
                .contentType(image.type())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .body(new FileSystemResource(image.path()));
    }
}
