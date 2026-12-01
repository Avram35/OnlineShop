package fin.onlineshop.shipping.controller;

import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.order.dto.OrderDetailResponse;
import fin.onlineshop.shipping.dto.ReturnCreateRequest;
import fin.onlineshop.shipping.service.ReturnService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// Kupac ili gost trazi povracaj cele porudzbine. Vlasnistvo proverava ReturnService (isto kao za pregled).
@RestController
public class ReturnController {

    private final ReturnService returnService;

    public ReturnController(ReturnService returnService)
    {
        this.returnService = returnService;
    }

    @PostMapping("/api/orders/{id}/return")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDetailResponse requestReturn(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, @Valid @RequestBody ReturnCreateRequest body, HttpServletRequest request)
    {
        return returnService.request(user, id, body.reason(), request);
    }
}
