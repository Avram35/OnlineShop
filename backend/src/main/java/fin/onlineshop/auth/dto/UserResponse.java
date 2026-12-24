package fin.onlineshop.auth.dto;

import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.entity.UserAccount;

public record UserResponse(Long id, String firstName, String lastName, String email, Role role) implements LoginResult {

    public static UserResponse of(UserAccount account) {
        return new UserResponse(account.getId(), account.getFirstName(), account.getLastName(), account.getEmail(), account.getRole());
    }
}
