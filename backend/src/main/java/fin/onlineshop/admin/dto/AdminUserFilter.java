package fin.onlineshop.admin.dto;

import fin.onlineshop.auth.entity.Role;
import jakarta.validation.constraints.Size;

// /api/admin/users?q=&role=&active=  (nije poslato = bez tog filtera)
// q trazi po imenu, prezimenu i emailu.
public record AdminUserFilter(
        @Size(max = 100, message = "Najviše 100 znakova!")
        String q,

        Role role,

        Boolean active
) {
}
