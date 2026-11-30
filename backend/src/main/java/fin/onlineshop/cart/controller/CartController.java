package fin.onlineshop.cart.controller;

import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.cart.dto.AddCartItemRequest;
import fin.onlineshop.cart.dto.CartResponse;
import fin.onlineshop.cart.dto.UpdateCartItemRequest;
import fin.onlineshop.cart.service.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Korpa radi i za gosta (kolacic CART_TOKEN) i za prijavljenog (sesija).
// SecurityConfig: /api/cart/** permitAll; POST/PATCH/DELETE i dalje traze CSRF token.
// Sve putanje vracaju celu korpu.
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService)
    {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse cart(@AuthenticationPrincipal CurrentUser user, HttpServletRequest request, HttpServletResponse response)
    {
        return cartService.view(user, request, response);
    }

    @PostMapping("/items")
    public CartResponse add(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody AddCartItemRequest body, HttpServletRequest request, HttpServletResponse response)
    {
        return cartService.add(user, body.productId(), body.quantity(), request, response);
    }

    @PatchMapping("/items/{id}")
    public CartResponse update(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, @Valid @RequestBody UpdateCartItemRequest body, HttpServletRequest request, HttpServletResponse response)
    {
        return cartService.update(user, id, body.quantity(), request, response);
    }

    @DeleteMapping("/items/{id}")
    public CartResponse remove(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, HttpServletRequest request, HttpServletResponse response)
    {
        return cartService.remove(user, id, request, response);
    }
}
