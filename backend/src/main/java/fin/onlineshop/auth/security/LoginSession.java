package fin.onlineshop.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

@Component
public class LoginSession {

    private final SecurityContextRepository securityContextRepository;

    public LoginSession(SecurityContextRepository securityContextRepository)
    {
        this.securityContextRepository = securityContextRepository;
    }

    public void open(CurrentUser user, HttpServletRequest request, HttpServletResponse response)
    {
        user.eraseCredentials();
        if (request.getSession(false) != null)
        {
            request.changeSessionId();
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
