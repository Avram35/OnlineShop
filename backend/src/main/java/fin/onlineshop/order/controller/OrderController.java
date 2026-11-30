package fin.onlineshop.order.controller;

import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.PageResponse;
import fin.onlineshop.order.dto.CheckoutRequest;
import fin.onlineshop.order.dto.OrderCreatedResponse;
import fin.onlineshop.order.dto.OrderDetailResponse;
import fin.onlineshop.order.dto.OrderSummary;
import fin.onlineshop.order.dto.TrackRequest;
import fin.onlineshop.order.dto.UnavailableResponse;
import fin.onlineshop.order.service.OrderService;
import fin.onlineshop.order.service.OrderUnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// Porudzbine kupca i gosta.
// SecurityConfig: POST /api/orders, /track, /{id}/cancel i GET /{id} su otvoreni i za gosta.
// OrderService za svaku porudzbinu proverava da li je tvoja. GET /api/orders (lista) samo prijavljen.
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService)
    {
        this.orderService = orderService;
    }

    // potvrda kupovine iz korpe
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderCreatedResponse checkout(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody CheckoutRequest body, HttpServletRequest request, HttpServletResponse response)
    {
        return orderService.checkout(user, body, request, response);
    }

    // moje porudzbine, najnovije prve
    @GetMapping
    public PageResponse<OrderSummary> myOrders(@AuthenticationPrincipal CurrentUser user, @PageableDefault(size = 12) Pageable pageable)
    {
        return PageResponse.of(orderService.myOrders(user, pageable));
    }

    @GetMapping("/{id}")
    public OrderDetailResponse detail(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, HttpServletRequest request)
    {
        return orderService.detail(user, id, request);
    }

    // gost: broj porudzbine + email
    @PostMapping("/track")
    public OrderDetailResponse track(@Valid @RequestBody TrackRequest body, HttpServletRequest request)
    {
        return orderService.track(body, request);
    }

    @PostMapping("/{id}/cancel")
    public OrderDetailResponse cancel(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, HttpServletRequest request)
    {
        return orderService.cancel(user, id, request);
    }

    // 409 sa spiskom stavki kojih nema (MVP 7.3)
    @ExceptionHandler(OrderUnavailableException.class)
    ResponseEntity<UnavailableResponse> handleUnavailable(OrderUnavailableException e)
    {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new UnavailableResponse(e.getMessage(), e.getUnavailable()));
    }
}
