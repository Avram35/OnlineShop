package fin.onlineshop.auth.service;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;

// Spring Security ovde trazi nalog po emailu kad proverava lozinku.
@Service
public class AccountUserDetailsService implements UserDetailsService {

    private final UserAccountRepository users;

    public AccountUserDetailsService(UserAccountRepository users) 
    {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) 
    {
        return users.findByEmail(AuthService.normalizeEmail(email))
                .map(CurrentUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Nalog ne postoji!"));
    }
}
