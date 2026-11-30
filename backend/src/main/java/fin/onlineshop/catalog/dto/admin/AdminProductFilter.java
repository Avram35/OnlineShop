package fin.onlineshop.catalog.dto.admin;

import jakarta.validation.constraints.Size;

// /api/admin/products?q=&categoryId=&active=false
// categoryId je tacno ta kategorija (bez podkategorija); active nije poslato = svi proizvodi.
public record AdminProductFilter(
        @Size(max = 100, message = "Najviše 100 znakova!")
        String q,

        Integer categoryId,

        Boolean active
) {
}
