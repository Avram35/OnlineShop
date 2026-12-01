package fin.onlineshop.catalog.controller;

import fin.onlineshop.catalog.dto.AttributeGroupResponse;
import fin.onlineshop.catalog.dto.CategoryResponse;
import fin.onlineshop.catalog.dto.ProductDetailResponse;
import fin.onlineshop.catalog.dto.ProductFilter;
import fin.onlineshop.catalog.dto.ProductListItem;
import fin.onlineshop.catalog.service.CatalogService;
import fin.onlineshop.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Javni katalog: samo GET, dostupno svima (SecurityConfig: GET /api/catalog/** permitAll).
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService)
    {
        this.catalogService = catalogService;
    }

    @GetMapping("/categories")
    public List<CategoryResponse> categories()
    {
        return catalogService.categoryTree();
    }

    @GetMapping("/attributes")
    public List<AttributeGroupResponse> attributes()
    {
        return catalogService.attributeGroups();
    }

    // ?q=&categoryId=&minPrice=&maxPrice=&attributeIds=6,1,4&sort=price,asc&page=0&size=12
    // size najvise 50 (spring.data.web.pageable.max-page-size)
    @GetMapping("/products")
    public PageResponse<ProductListItem> products(@Valid ProductFilter filter, @PageableDefault(size = 12, sort = "name") Pageable pageable)
    {
        return PageResponse.of(catalogService.search(filter, pageable));
    }

    @GetMapping("/products/{id}")
    public ProductDetailResponse product(@PathVariable Long id)
    {
        return catalogService.product(id);
    }
}
