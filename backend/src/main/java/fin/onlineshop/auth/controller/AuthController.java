package fin.onlineshop.auth.controller;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.auth.dto.LoginRequest;
import fin.onlineshop.auth.dto.RegisterRequest;
import fin.onlineshop.auth.dto.UserResponse;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.auth.security.KnownDeviceCookie;
import fin.onlineshop.auth.service.AuthService;
import fin.onlineshop.auth.service.LoginThrottle;
import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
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
    private final SecurityContextRepository securityContextRepository;

    private final UserAccountRepository users;
    private final LoginThrottle loginThrottle;
    private final KnownDeviceCookie knownDevice;
    private final AuditService audit;

    public AuthController(AuthService authService, AuthenticationManager authenticationManager, SecurityContextRepository securityContextRepository,
                          UserAccountRepository users, LoginThrottle loginThrottle, KnownDeviceCookie knownDevice, AuditService audit)
    {
        this.audit = audit;
        this.users = users;
        this.loginThrottle = loginThrottle;
        this.knownDevice = knownDevice;
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request, HttpServletResponse response)
     {
        UserAccount account = authService.register(body);
        startSession(account.getEmail(), body.password(), request, response);
        knownDevice.remember(request, response, account);
        audit.record(AuditAction.ACCOUNT_REGISTERED, AuditService.user(account.getId()));
        return UserResponse.of(account);
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response)
     {
        String email = AuthService.normalizeEmail(body.email());
        Optional<UserAccount> known = users.findByEmail(email);
        String attemptKey = known
                .flatMap(account -> knownDevice.deviceId(request, account).map(device -> "device|" + account.getId() + "|" + device))
                .orElse("account|" + email);
        long wait = loginThrottle.tryAttempt(attemptKey);
        if (wait > 0)
        {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(wait));
            String time = wait < 60 ? wait + " s" : (wait + 59) / 60 + " min";
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Previše pokušaja. Pokušajte ponovo za " + time + "!");
        }

        CurrentUser principal;
        try
        {
            principal = startSession(email, body.password(), request, response);
        }
        catch (ApiException e)
        {
            audit.record(AuditAction.LOGIN_FAILED, known.map(a -> AuditService.user(a.getId())).orElse(null));
            throw e;
        }
        loginThrottle.success(attemptKey);
        UserAccount account = authService.currentAccount(principal);
        knownDevice.remember(request, response, account);
        audit.record(AuditAction.LOGIN_SUCCESS, AuditService.user(account.getId()));
        return UserResponse.of(account);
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

    private CurrentUser startSession(String email, String password, HttpServletRequest request, HttpServletResponse response)
    {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(AuthService.normalizeEmail(email), password));
        } catch (AuthenticationException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Pogrešan email ili lozinka!");
        }

        if (request.getSession(false) != null) 
        {
            request.changeSessionId();
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return (CurrentUser) authentication.getPrincipal();
    }
}
