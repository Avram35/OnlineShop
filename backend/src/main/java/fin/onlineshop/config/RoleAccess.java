package fin.onlineshop.config;

import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.security.CurrentUser;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.function.Supplier;

class RoleAccess implements AuthorizationManager<RequestAuthorizationContext> {

    static class TwoFactorMissing extends AuthorizationDecision {
        TwoFactorMissing()
        {
            super(false);
        }
    }

    private final AuthorizationManager<RequestAuthorizationContext> roles;
    private final boolean adminNeedsTwoFactor;

    RoleAccess(boolean adminNeedsTwoFactor, String... roles)
    {
        this.roles = AuthorityAuthorizationManager.hasAnyRole(roles);
        this.adminNeedsTwoFactor = adminNeedsTwoFactor;
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication, RequestAuthorizationContext context)
    {
        AuthorizationResult result = roles.authorize(authentication, context);
        if (adminNeedsTwoFactor && result != null && result.isGranted()
                && authentication.get().getPrincipal() instanceof CurrentUser user && user.getRole() == Role.ADMIN && !user.hasTwoFactor())
        {
            return new TwoFactorMissing();
        }
        return result;
    }
}
