package fin.onlineshop.catalog.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST i PUT /api/admin/categories. parentId nije poslato = kategorija na vrhu.
public record CategoryRequest(
        @NotBlank(message = "Unesite naziv!")
        @Size(max = 100, message = "Najviše 100 znakova!")
        String name,

        Integer parentId
) {
}
