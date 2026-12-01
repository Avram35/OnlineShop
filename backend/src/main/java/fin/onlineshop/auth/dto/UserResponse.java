package fin.onlineshop.auth.dto;

import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.entity.UserAccount;

// Odgovor za /register, /login i /me: {id, firstName, lastName, email, role}. Nikad hes lozinke.
public record UserResponse(Long id, String firstName, String lastName, String email, Role role) {

    public static UserResponse of(UserAccount account) {
        return new UserResponse(account.getId(), account.getFirstName(), account.getLastName(), account.getEmail(), account.getRole());
    }
}
