package fin.onlineshop.auth.controller;

import fin.onlineshop.auth.dto.PasswordChangeRequest;
import fin.onlineshop.auth.dto.PasswordResetConfirmRequest;
import fin.onlineshop.auth.dto.PasswordResetRequest;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.auth.security.LoginSession;
import fin.onlineshop.auth.service.LoginThrottle;
import fin.onlineshop.auth.service.PasswordService;
import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PasswordController {

    private final PasswordService passwordService;
    private final LoginSession loginSession;
    private final LoginThrottle throttle;

    public PasswordController(PasswordService passwordService, LoginSession loginSession, LoginThrottle throttle)
    {
        this.throttle = throttle;
        this.passwordService = passwordService;
        this.loginSession = loginSession;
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

    @PutMapping("/api/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal CurrentUser principal, @Valid @RequestBody PasswordChangeRequest body,
                               HttpServletRequest request, HttpServletResponse response)
    {
        if (principal == null)
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!");
        }
        String key = "change-password|" + principal.getId();
        throttle.check(key, response);
        UserAccount account = passwordService.changePassword(principal, body.currentPassword(), body.newPassword());
        throttle.success(key);
        loginSession.open(new CurrentUser(account), request, response);
    }
}
