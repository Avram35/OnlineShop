package fin.onlineshop.catalog.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST i PUT /api/admin/attributes  {"name": "RAM", "value": "64 GB"}
public record AttributeRequest(
        @NotBlank(message = "Unesite naziv!")
        @Size(max = 60, message = "Najviše 60 znakova!")
        String name,

        @NotBlank(message = "Unesite vrednost!")
        @Size(max = 100, message = "Najviše 100 znakova!")
        String value
) {
}
