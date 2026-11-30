package fin.onlineshop.config;

import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

// Prvi administrator iz .env (ADMIN_EMAIL, ADMIN_PASSWORD). 
// Pravi se samo ako nalog sa tim emailom ne postoji, pa lozinka iz .env posle toga nista ne menja. 
// Registracijom se dobija samo CUSTOMER.
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserAccountRepository users, PasswordEncoder passwordEncoder, @Value("${shop.admin.email:}") String email, @Value("${shop.admin.password:}") String password) 
    {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) 
    {
        if (email.isEmpty()) 
        {
            log.info("ADMIN_EMAIL nije postavljen, prvi administrator se ne pravi.");
            return;
        }

        if (users.existsByEmail(email)) 
        {
            return;
        }

        if (password.length() < 10) 
        {
            log.warn("ADMIN_PASSWORD mora imati najmanje 10 znakova, administrator nije napravljen.");
            return;
        }
        
        UserAccount admin = new UserAccount(email, passwordEncoder.encode(password), "Admin", "Admin");
        admin.setRole(Role.ADMIN);
        users.save(admin);
        log.info("Napravljen prvi administrator: {}", email);
    }
}
