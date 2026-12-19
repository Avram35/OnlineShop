package fin.onlineshop.auth.service;

import fin.onlineshop.auth.entity.PasswordResetToken;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.PasswordResetTokenRepository;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.ApiException;
import fin.onlineshop.common.Hashing;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

// Zaboravljena lozinka i promena lozinke uz staru.
// Posle promene lozinke sve ostale sesije tog korisnika prestaju da vaze (SessionCheckFilter).
@Service
public class PasswordService {

    private static final Logger log = LoggerFactory.getLogger(PasswordService.class);
    private static final String INVALID_LINK = "Link nije ispravan ili je istekao!";

    private final UserAccountRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final String frontendUrl;
    private final Duration validFor;

    public PasswordService(UserAccountRepository users, PasswordResetTokenRepository tokens, PasswordEncoder passwordEncoder,
                           @Value("${shop.frontend-url}") String frontendUrl,
                           @Value("${shop.password-reset-minutes:60}") long minutes)
    {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        this.validFor = Duration.ofMinutes(minutes);
    }

    // Odgovor je uvek isti (204), i kad nalog ne postoji, da se ne otkrije ko ima nalog.
    // Za MVP se email ne salje: link ide u log backenda.
    @Transactional
    public void requestReset(String email)
    {
        UserAccount account = users.findByEmail(AuthService.normalizeEmail(email))
                .filter(UserAccount::isActive)
                .filter(a -> a.getDeletedAt() == null)
                .orElse(null);
        if (account == null)
        {
            return;
        }

        tokens.deleteByUser(account.getId()); // vazi samo poslednji link
        String token = Hashing.newToken();
        tokens.save(new PasswordResetToken(account, Hashing.sha256(token), LocalDateTime.now().plus(validFor)));

        log.info("Link za novu lozinku ({}): {}/reset-lozinke?token={}", account.getEmail(), frontendUrl, token);
    }

    // Link vazi jednom i najvise sat vremena. Sve greske sa linkom daju istu poruku.
    @Transactional
    public void confirmReset(String token, String newPassword)
    {
        if (!Hashing.isToken(token))
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, INVALID_LINK);
        }
        PasswordResetToken reset = tokens.findForUpdate(Hashing.sha256(token))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, INVALID_LINK));

        UserAccount account = reset.getUserAccount();
        if (reset.isUsed() || !reset.getExpiresAt().isAfter(LocalDateTime.now()) || !account.isActive() || account.getDeletedAt() != null)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, INVALID_LINK);
        }
        checkLength(newPassword);

        account.setPasswordHash(passwordEncoder.encode(newPassword));
        tokens.deleteByUser(account.getId()); // iskorisceni link se brise, pa drugi put daje istu gresku
    }

    // Vraca nalog sa novom lozinkom, da kontroler osvezi sesiju u kojoj je lozinka promenjena.
    @Transactional
    public UserAccount changePassword(CurrentUser principal, String currentPassword, String newPassword)
    {
        UserAccount account = users.findById(principal.getId())
                .filter(UserAccount::isActive)
                .filter(a -> a.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!"));

        if (!passwordEncoder.matches(currentPassword, account.getPasswordHash()))
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Trenutna lozinka nije tačna!", Map.of("currentPassword", "Trenutna lozinka nije tačna!"));
        }
        checkLength(newPassword);

        account.setPasswordHash(passwordEncoder.encode(newPassword));
        tokens.deleteByUser(account.getId());
        return account;
    }

    // BCrypt koristi samo prva 72 bajta; slova sa kvacicama zauzimaju po 2 bajta
    private static void checkLength(String password)
    {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("newPassword", "Lozinka je predugačka!"));
        }
    }
}
