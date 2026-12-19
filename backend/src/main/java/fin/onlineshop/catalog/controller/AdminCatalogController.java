package fin.onlineshop.catalog.controller;

import fin.onlineshop.catalog.dto.admin.ActiveRequest;
import fin.onlineshop.catalog.dto.admin.AdminCategoryResponse;
import fin.onlineshop.catalog.dto.admin.AdminProductFilter;
import fin.onlineshop.catalog.dto.admin.AdminProductListItem;
import fin.onlineshop.catalog.dto.admin.AdminProductResponse;
import fin.onlineshop.catalog.dto.admin.AttributeRequest;
import fin.onlineshop.catalog.dto.admin.CategoryRequest;
import fin.onlineshop.catalog.dto.admin.ProductRequest;
import fin.onlineshop.catalog.dto.admin.StockRequest;
import fin.onlineshop.catalog.dto.admin.StockResponse;
import fin.onlineshop.catalog.dto.AttributeResponse;
import fin.onlineshop.catalog.service.AdminCatalogService;
import fin.onlineshop.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

// Vodjenje kataloga. Samo ADMIN: SecurityConfig vec ima /api/admin/** -> hasRole("ADMIN").
// Svi zahtevi osim GET traze CSRF token (X-XSRF-TOKEN), kao i ostatak aplikacije.
// Kategorije i karakteristike admin cita preko javnih GET /api/catalog/categories i /attributes.
@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/admin")
public class AdminCatalogController {

    private final AdminCatalogService adminCatalogService;

    public AdminCatalogController(AdminCatalogService adminCatalogService)
    {
        this.adminCatalogService = adminCatalogService;
    }

    // ?q=&categoryId=&active=false&sort=id,desc&page=0&size=20 (vidi i neaktivne)
    @GetMapping("/products")
    public PageResponse<AdminProductListItem> products(@Valid AdminProductFilter filter, @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable)
    {
        return PageResponse.of(adminCatalogService.products(filter, pageable));
    }

    @GetMapping("/products/{id}")
    public AdminProductResponse product(@PathVariable Long id)
    {
        return adminCatalogService.product(id);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProductResponse createProduct(@Valid @RequestBody ProductRequest body)
    {
        return adminCatalogService.createProduct(body);
    }

    @PutMapping("/products/{id}")
    public AdminProductResponse updateProduct(@PathVariable Long id, @Valid @RequestBody ProductRequest body)
    {
        return adminCatalogService.updateProduct(id, body);
    }

    // umesto brisanja, samo se menja active=true/false
    @PatchMapping("/products/{id}/active")
    public AdminProductResponse setActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest body)
    {
        return adminCatalogService.setActive(id, body.active());
    }

    // multipart/form-data, polje "file": JPG, PNG ili WebP do 2 MB (proverava ProductImageStorage)
    @PostMapping("/products/{id}/image")
    public AdminProductResponse uploadImage(@PathVariable Long id, @RequestParam(name = "file", required = false) MultipartFile file)
    {
        return adminCatalogService.uploadImage(id, file);
    }

    @DeleteMapping("/products/{id}/image")
    public AdminProductResponse deleteImage(@PathVariable Long id)
    {
        return adminCatalogService.deleteImage(id);
    }

    @PutMapping("/stock/{productId}")
    public StockResponse setStock(@PathVariable Long productId, @Valid @RequestBody StockRequest body)
    {
        return adminCatalogService.setStock(productId, body.quantity());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCategoryResponse createCategory(@Valid @RequestBody CategoryRequest body)
    {
        return adminCatalogService.createCategory(body);
    }

    @PutMapping("/categories/{id}")
    public AdminCategoryResponse updateCategory(@PathVariable Integer id, @Valid @RequestBody CategoryRequest body)
    {
        return adminCatalogService.updateCategory(id, body);
    }

    @PostMapping("/attributes")
    @ResponseStatus(HttpStatus.CREATED)
    public AttributeResponse createAttribute(@Valid @RequestBody AttributeRequest body)
    {
        return adminCatalogService.createAttribute(body);
    }

    @PutMapping("/attributes/{id}")
    public AttributeResponse updateAttribute(@PathVariable Integer id, @Valid @RequestBody AttributeRequest body)
    {
        return adminCatalogService.updateAttribute(id, body);
    }
}
