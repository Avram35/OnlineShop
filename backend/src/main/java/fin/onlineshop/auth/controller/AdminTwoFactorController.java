package fin.onlineshop.auth.controller;

import fin.onlineshop.auth.dto.BackupCodesResponse;
import fin.onlineshop.auth.dto.TwoFactorCodeRequest;
import fin.onlineshop.auth.dto.TwoFactorConfirmRequest;
import fin.onlineshop.auth.dto.TwoFactorSetupRequest;
import fin.onlineshop.auth.dto.TwoFactorSetupResponse;
import fin.onlineshop.auth.dto.TwoFactorStatusResponse;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.auth.security.LoginSession;
import fin.onlineshop.auth.service.AuthService;
import fin.onlineshop.auth.service.LoginThrottle;
import fin.onlineshop.auth.service.TwoFactorService;
import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/admin/2fa")
public class AdminTwoFactorController {

    private final TwoFactorService twoFactor;
    private final AuthService authService;
    private final LoginSession loginSession;
    private final LoginThrottle throttle;

    public AdminTwoFactorController(TwoFactorService twoFactor, AuthService authService, LoginSession loginSession, LoginThrottle throttle)
    {
        this.twoFactor = twoFactor;
        this.authService = authService;
        this.loginSession = loginSession;
        this.throttle = throttle;
    }

    @GetMapping
    public TwoFactorStatusResponse status(@AuthenticationPrincipal CurrentUser admin)
    {
        return twoFactor.status(idOf(admin));
    }

    @PostMapping("/setup")
    public TwoFactorSetupResponse setup(@AuthenticationPrincipal CurrentUser admin, @Valid @RequestBody TwoFactorSetupRequest body, HttpServletResponse response)
    {
        String key = limit(admin, response);
        TwoFactorSetupResponse result = twoFactor.setup(admin.getId(), body.password());
        throttle.success(key);
        return result;
    }

    @PostMapping("/enable")
    public BackupCodesResponse enable(@AuthenticationPrincipal CurrentUser admin, @Valid @RequestBody TwoFactorCodeRequest body,
                                      HttpServletRequest request, HttpServletResponse response)
    {
        String key = limit(admin, response);
        BackupCodesResponse result = new BackupCodesResponse(twoFactor.enable(admin.getId(), body.code()));
        throttle.success(key);
        reopenSession(admin, request, response);
        return result;
    }

    @PostMapping("/backup-codes")
    public BackupCodesResponse newBackupCodes(@AuthenticationPrincipal CurrentUser admin, @Valid @RequestBody TwoFactorConfirmRequest body, HttpServletResponse response)
    {
        String key = limit(admin, response);
        BackupCodesResponse result = new BackupCodesResponse(twoFactor.newBackupCodes(admin.getId(), body.password(), body.code()));
        throttle.success(key);
        return result;
    }

    @PostMapping("/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@AuthenticationPrincipal CurrentUser admin, @Valid @RequestBody TwoFactorConfirmRequest body,
                        HttpServletRequest request, HttpServletResponse response)
    {
        String key = limit(admin, response);
        twoFactor.disable(admin.getId(), body.password(), body.code());
        throttle.success(key);
        reopenSession(admin, request, response);
    }

    private String limit(CurrentUser admin, HttpServletResponse response)
    {
        String key = "2fa-settings|" + idOf(admin);
        throttle.check(key, response);
        return key;
    }

    private void reopenSession(CurrentUser admin, HttpServletRequest request, HttpServletResponse response)
    {
        UserAccount account = authService.currentAccount(admin);
        loginSession.open(new CurrentUser(account), request, response);
    }

    private static Long idOf(CurrentUser admin)
    {
        if (admin == null)
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!");
        }
        return admin.getId();
    }
}
