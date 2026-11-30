package fin.onlineshop.catalog.dto.admin;

import jakarta.validation.constraints.NotNull;

// PATCH /api/admin/products/{id}/active  {"active": false}
public record ActiveRequest(
        @NotNull(message = "Pošaljite active: true ili false!")
        Boolean active
) {
}
