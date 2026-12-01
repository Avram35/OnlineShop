package fin.onlineshop.admin.dto;

import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.entity.UserAccount;

// Korisnik u listi i posle izmene. Nikad hes lozinke.
public record AdminUserResponse(Long id, String firstName, String lastName, String email, Role role, boolean active) {

    public static AdminUserResponse of(UserAccount account)
    {
        return new AdminUserResponse(account.getId(), account.getFirstName(), account.getLastName(), account.getEmail(), account.getRole(), account.isActive());
    }
}
