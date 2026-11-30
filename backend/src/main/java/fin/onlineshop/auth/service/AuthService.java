package fin.onlineshop.auth.service;

import fin.onlineshop.auth.dto.RegisterRequest;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.ApiException;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@Service
public class AuthService {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserAccountRepository users, PasswordEncoder passwordEncoder) 
    {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    // Isti email bez obzira na velika i mala slova i razmake oko njega.
    public static String normalizeEmail(String email) 
    {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    // Novi nalog je uvek CUSTOMER, ulogu menja samo admin.
    @Transactional
    public UserAccount register(RegisterRequest request) 
    {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("password", "Lozinka je predugačka!"));
        }

        String email = normalizeEmail(request.email());

        if (users.existsByEmail(email))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Nalog sa ovim emailom već postoji!", Map.of("email", "Nalog sa ovim emailom već postoji!"));
        }

        UserAccount account = new UserAccount(email, passwordEncoder.encode(request.password()), request.firstName().trim(), request.lastName().trim());

        return users.save(account);
    }

    // Za /me: uvek iz baze (ime, uloga i aktivnost mogu da se promene posle prijave).
    @Transactional(readOnly = true)
    public UserAccount currentAccount(CurrentUser principal)
    {
        return users.findById(principal.getId())
                    .filter(UserAccount::isActive)
                    .filter(account -> account.getDeletedAt() == null)
                    .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!"));
    }
}
