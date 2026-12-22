package fin.onlineshop.auth.controller;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.auth.dto.LoginRequest;
import fin.onlineshop.auth.dto.LoginResult;
import fin.onlineshop.auth.dto.RegisterRequest;
import fin.onlineshop.auth.dto.TwoFactorCodeRequest;
import fin.onlineshop.auth.dto.TwoFactorRequiredResponse;
import fin.onlineshop.auth.dto.UserResponse;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.auth.security.KnownDeviceCookie;
import fin.onlineshop.auth.security.LoginSession;
import fin.onlineshop.auth.service.AuthService;
import fin.onlineshop.auth.service.LoginThrottle;
import fin.onlineshop.auth.service.TwoFactorService;
import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final LoginSession loginSession;

    private final UserAccountRepository users;
    private final LoginThrottle loginThrottle;
    private final KnownDeviceCookie knownDevice;
    private final AuditService audit;
    private final TwoFactorService twoFactor;

    public AuthController(AuthService authService, AuthenticationManager authenticationManager, LoginSession loginSession,
                          UserAccountRepository users, LoginThrottle loginThrottle, KnownDeviceCookie knownDevice, AuditService audit, TwoFactorService twoFactor)
    {
        this.twoFactor = twoFactor;
        this.audit = audit;
        this.users = users;
        this.loginThrottle = loginThrottle;
        this.knownDevice = knownDevice;
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.loginSession = loginSession;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request, HttpServletResponse response)
     {
        UserAccount account = authService.register(body);
        loginSession.open(new CurrentUser(account), request, response);
        knownDevice.remember(request, response, account);
        audit.record(AuditAction.ACCOUNT_REGISTERED, AuditService.user(account.getId()));
        return UserResponse.of(account);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResult> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response)
     {
        String email = AuthService.normalizeEmail(body.email());
        Optional<UserAccount> known = users.findByEmail(email);
        String attemptKey = attemptKey(request, known, email);
        loginThrottle.check(attemptKey, response);

        CurrentUser principal;
        try
        {
            principal = checkPassword(email, body.password());
        }
        catch (ApiException e)
        {
            audit.record(AuditAction.LOGIN_FAILED, known.map(a -> AuditService.user(a.getId())).orElse(null));
            throw e;
        }
        loginThrottle.success(attemptKey);
        UserAccount account = authService.currentAccount(principal);
        if (account.needsTwoFactor())
        {
            loginSession.waitForSecondStep(principal, request);
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(new TwoFactorRequiredResponse(true));
        }
        return ResponseEntity.ok(finishLogin(principal, account, request, response));
    }

    @PostMapping("/login/2fa")
    public UserResponse loginSecondStep(@Valid @RequestBody TwoFactorCodeRequest body, HttpServletRequest request, HttpServletResponse response)
    {
        UserAccount account = loginSession.pending(request)
                .flatMap(login -> users.findById(login.accountId())
                        .filter(a -> a.isActive() && a.getDeletedAt() == null && a.needsTwoFactor())
                        .filter(a -> CurrentUser.stampOf(a).equals(login.stamp())))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Prijava je istekla. Prijavite se ponovo!"));

        String attemptKey = "2fa|" + attemptKey(request, Optional.of(account), account.getEmail());
        loginThrottle.check(attemptKey, response);
        if (!twoFactor.verify(account.getId(), body.code()))
        {
            audit.record(AuditAction.TWO_FACTOR_FAILED, AuditService.user(account.getId()));
            throw TwoFactorService.wrongCode();
        }
        loginThrottle.success(attemptKey);
        return finishLogin(new CurrentUser(account), account, request, response);
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal CurrentUser principal)
    {
        if (principal == null) 
        {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(UserResponse.of(authService.currentAccount(principal)));
    }

    private String attemptKey(HttpServletRequest request, Optional<UserAccount> known, String email)
    {
        return known
                .flatMap(account -> knownDevice.deviceId(request, account).map(device -> "device|" + account.getId() + "|" + device))
                .orElse("account|" + email);
    }

    private UserResponse finishLogin(CurrentUser principal, UserAccount account, HttpServletRequest request, HttpServletResponse response)
    {
        loginSession.open(principal, request, response);
        knownDevice.remember(request, response, account);
        audit.record(AuditAction.LOGIN_SUCCESS, AuditService.user(account.getId()));
        return UserResponse.of(account);
    }

    private CurrentUser checkPassword(String email, String password)
    {
        try
        {
            Authentication authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email, password));
            return (CurrentUser) authentication.getPrincipal();
        }
        catch (AuthenticationException e)
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Pogrešan email ili lozinka!");
        }
    }
}
