package fin.onlineshop.admin.dto;

import jakarta.validation.constraints.NotNull;

// PUT /api/admin/users/{id}/active  {"active": false}
public record UserActiveRequest(
        @NotNull(message = "Pošaljite active: true ili false!")
        Boolean active
) {
}
