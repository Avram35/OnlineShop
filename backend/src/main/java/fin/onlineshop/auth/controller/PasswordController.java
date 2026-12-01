package fin.onlineshop.auth.controller;

import fin.onlineshop.auth.dto.PasswordChangeRequest;
import fin.onlineshop.auth.dto.PasswordResetConfirmRequest;
import fin.onlineshop.auth.dto.PasswordResetRequest;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.auth.service.PasswordService;
import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// Zaboravljena lozinka (javno, pod /api/auth) i promena lozinke (samo prijavljen, pod /api/account).
@RestController
public class PasswordController {

    private final PasswordService passwordService;
    private final SecurityContextRepository securityContextRepository;

    public PasswordController(PasswordService passwordService, SecurityContextRepository securityContextRepository)
    {
        this.passwordService = passwordService;
        this.securityContextRepository = securityContextRepository;
    }

    @PostMapping("/api/auth/password-reset/request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void requestReset(@Valid @RequestBody PasswordResetRequest body)
    {
        passwordService.requestReset(body.email());
    }

    @PostMapping("/api/auth/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReset(@Valid @RequestBody PasswordResetConfirmRequest body)
    {
        passwordService.confirmReset(body.token(), body.newPassword());
    }

    // Ostale sesije korisnika se odjavljuju, a ova ostaje prijavljena (sa novim ID-jem sesije).
    @PutMapping("/api/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal CurrentUser principal, @Valid @RequestBody PasswordChangeRequest body,
                               HttpServletRequest request, HttpServletResponse response)
    {
        if (principal == null)
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!");
        }
        UserAccount account = passwordService.changePassword(principal, body.currentPassword(), body.newPassword());

        CurrentUser refreshed = new CurrentUser(account);
        refreshed.eraseCredentials(); // hash lozinke se ne cuva u sesiji
        request.changeSessionId();

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(refreshed, null, refreshed.getAuthorities()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
