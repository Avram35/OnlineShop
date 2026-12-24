package fin.onlineshop.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Component
public class LoginSession {

    private static final String PENDING = "PENDING_TWO_FACTOR_LOGIN";
    private static final Duration PENDING_FOR = Duration.ofMinutes(5);

    public record PendingLogin(Long accountId, String stamp, Instant expiresAt) implements Serializable { }

    private final SecurityContextRepository securityContextRepository;

    public LoginSession(SecurityContextRepository securityContextRepository)
    {
        this.securityContextRepository = securityContextRepository;
    }

    public void waitForSecondStep(CurrentUser user, HttpServletRequest request)
    {
        if (request.getSession(false) != null)
        {
            request.changeSessionId();
        }
        request.getSession().setAttribute(PENDING, new PendingLogin(user.getId(), user.getPasswordStamp(), Instant.now().plus(PENDING_FOR)));
    }

    public Optional<PendingLogin> pending(HttpServletRequest request)
    {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute(PENDING) instanceof PendingLogin login && login.expiresAt().isAfter(Instant.now())
                ? Optional.of(login) : Optional.empty();
    }

    public void open(CurrentUser user, HttpServletRequest request, HttpServletResponse response)
    {
        user.eraseCredentials();
        if (request.getSession(false) != null)
        {
            request.changeSessionId();
            request.getSession().removeAttribute(PENDING);
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
