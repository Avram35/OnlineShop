package fin.onlineshop.auth.controller;

import fin.onlineshop.auth.dto.AccountDeleteRequest;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.auth.security.KnownDeviceCookie;
import fin.onlineshop.auth.service.AccountDeletionService;
import fin.onlineshop.auth.service.LoginThrottle;
import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
public class AccountController {

    private final AccountDeletionService accountDeletion;
    private final LoginThrottle throttle;
    private final KnownDeviceCookie knownDevice;

    public AccountController(AccountDeletionService accountDeletion, LoginThrottle throttle, KnownDeviceCookie knownDevice)
    {
        this.accountDeletion = accountDeletion;
        this.throttle = throttle;
        this.knownDevice = knownDevice;
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CurrentUser customer, @Valid @RequestBody AccountDeleteRequest body, Authentication authentication,
                       HttpServletRequest request, HttpServletResponse response)
    {
        if (customer == null)
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!");
        }
        String key = "delete-account|" + customer.getId();
        throttle.check(key, response);
        accountDeletion.delete(customer.getId(), body.password());
        throttle.success(key);

        new SecurityContextLogoutHandler().logout(request, response, authentication);
        new CookieClearingLogoutHandler("JSESSIONID").logout(request, response, authentication);
        knownDevice.forget(response, customer.getId());
    }
}
