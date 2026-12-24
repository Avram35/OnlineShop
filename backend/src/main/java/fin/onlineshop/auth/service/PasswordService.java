package fin.onlineshop.auth.service;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.auth.entity.PasswordResetToken;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.PasswordResetTokenRepository;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.ApiException;
import fin.onlineshop.common.Hashing;
import fin.onlineshop.mail.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class PasswordService {

    private static final Logger log = LoggerFactory.getLogger(PasswordService.class);
    private static final String INVALID_LINK = "Link nije ispravan ili je istekao!";

    private final UserAccountRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final LoginThrottle throttle;
    private final ApplicationEventPublisher events;
    private final String frontendUrl;
    private final Duration validFor;
    private final boolean logLink;

    public PasswordService(UserAccountRepository users, PasswordResetTokenRepository tokens, PasswordEncoder passwordEncoder, AuditService audit,
                           LoginThrottle throttle, ApplicationEventPublisher events,
                           @Value("${shop.frontend-url}") String frontendUrl,
                           @Value("${shop.password-reset-minutes:60}") long minutes,
                           @Value("${shop.password-reset-log-link:false}") boolean logLink)
    {
        this.throttle = throttle;
        this.events = events;
        this.logLink = logLink;
        this.audit = audit;
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        this.validFor = Duration.ofMinutes(minutes);
    }

    @Transactional
    public void requestReset(String email)
    {
        UserAccount account = users.findByEmail(AuthService.normalizeEmail(email))
                .filter(UserAccount::isActive)
                .filter(a -> a.getDeletedAt() == null)
                .orElse(null);
        if (account == null || throttle.tryAttempt("password-reset|" + account.getId()) > 0)
        {
            return;
        }

        tokens.deleteByUser(account.getId());
        String token = Hashing.newToken();
        tokens.save(new PasswordResetToken(account, Hashing.sha256(token), LocalDateTime.now().plus(validFor)));
        audit.record(AuditAction.PASSWORD_RESET_REQUESTED, AuditService.user(account.getId()));

        String link = frontendUrl + "/reset-lozinke?token=" + token;
        events.publishEvent(new Email(account.getEmail(), "Nova lozinka", """
                Zdravo,

                Neko je zatražio novu lozinku za vaš nalog u Online prodavnici. Novu lozinku postavite ovde:

                %s

                Link važi %d min i može da se iskoristi samo jednom.
                Ako niste vi tražili novu lozinku, samo zanemarite ovu poruku. Vaša lozinka ostaje ista.

                Online prodavnica
                """.formatted(link, validFor.toMinutes())));

        if (logLink)
        {
            log.info("Link za novu lozinku ({}): {}", account.getEmail(), link);
        }
        else
        {
            log.info("Zatrazena nova lozinka za nalog {}", account.getId());
        }
    }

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
        tokens.deleteByUser(account.getId());
        audit.record(AuditAction.PASSWORD_RESET, AuditService.user(account.getId()));
    }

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
        audit.record(AuditAction.PASSWORD_CHANGED, AuditService.user(account.getId()));
        return account;
    }

    private static void checkLength(String password)
    {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("newPassword", "Lozinka je predugačka!"));
        }
    }
}
