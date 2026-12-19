package fin.onlineshop.admin.dto;

import fin.onlineshop.auth.entity.Role;
import jakarta.validation.constraints.NotNull;

// PUT /api/admin/users/{id}/role  {"role": "MODERATOR"}. Nepoznata uloga -> 400.
public record RoleRequest(
        @NotNull(message = "Izaberite ulogu!")
        Role role
) {
}
