package fin.onlineshop.auth.security;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.common.Hashing;

import java.util.Collection;
import java.util.List;

public class CurrentUser implements UserDetails, CredentialsContainer {

    private final Long id;
    private final String email;
    private final Role role;
    private final boolean enabled;
    private final boolean twoFactor;
    private final String passwordStamp;
    private String passwordHash;

    public CurrentUser(UserAccount account)
    {
        this.id = account.getId();
        this.email = account.getEmail();
        this.role = account.getRole();
        this.enabled = account.isActive() && account.getDeletedAt() == null;
        this.twoFactor = account.isTotpEnabled();
        this.passwordHash = account.getPasswordHash();
        this.passwordStamp = stampOf(account);
    }

    public static String stampOf(UserAccount account)
    {
        return Hashing.sha256(account.getPasswordHash() + (account.isTotpEnabled() ? "|2fa" : ""));
    }

    public String getPasswordStamp() { return passwordStamp; }

    public Long getId() { return id; }

    public Role getRole() { return role; }

    public boolean hasTwoFactor() { return twoFactor; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() 
    {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return email; }

    @Override
    public boolean isEnabled() { return enabled; }

    @Override
    public void eraseCredentials() { passwordHash = null; }
}
