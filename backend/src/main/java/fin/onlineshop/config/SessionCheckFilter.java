package fin.onlineshop.config;

import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// Za svaki zahtev prijavljenog korisnika proverava u bazi da nalog i dalje vazi:
// postoji, aktivan je, nije obrisan, a lozinka i uloga nisu promenjene posle prijave.
// Ako ne vazi, sesija se brise i zahtev nastavlja kao gost (zasticene putanje daju 401).
// Tako promena ili reset lozinke odjavljuje sve druge uredjaje, deaktiviran nalog odmah gubi pristup,
// a korisnik kome admin promeni ulogu mora ponovo da se prijavi (nova uloga vazi od sledece prijave).
public class SessionCheckFilter extends OncePerRequestFilter {

    private final UserAccountRepository users;

    public SessionCheckFilter(UserAccountRepository users)
    {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user)
        {
            boolean valid = users.findById(user.getId())
                    .filter(account -> account.isActive() && account.getDeletedAt() == null)
                    .filter(account -> account.getRole() == user.getRole())
                    .map(account -> CurrentUser.stampOf(account).equals(user.getPasswordStamp()))
                    .orElse(false);
            if (!valid)
            {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null)
                {
                    session.invalidate();
                }
            }
        }
        chain.doFilter(request, response);
    }
}
