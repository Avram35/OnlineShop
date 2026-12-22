package fin.onlineshop.shipping.controller;

import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.PageResponse;
import fin.onlineshop.order.entity.OrderStatus;
import fin.onlineshop.shipping.dto.CancelOrderRequest;
import fin.onlineshop.shipping.dto.ModeratorOrderItem;
import fin.onlineshop.shipping.dto.ModeratorOrderResponse;
import fin.onlineshop.shipping.dto.ShipmentRequest;
import fin.onlineshop.shipping.service.ShippingService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
@RestController
@RequestMapping("/api/moderator/orders")
public class ModeratorOrderController {

    private final ShippingService shippingService;

    public ModeratorOrderController(ShippingService shippingService)
    {
        this.shippingService = shippingService;
    }

    @GetMapping
    public PageResponse<ModeratorOrderItem> list(@RequestParam(required = false) OrderStatus status, @PageableDefault(size = 20) Pageable pageable)
    {
        return PageResponse.of(shippingService.list(status, pageable));
    }

    @GetMapping("/{id}")
    public ModeratorOrderResponse detail(@PathVariable Long id)
    {
        return shippingService.detail(id);
    }

    @PreAuthorize("hasRole('MODERATOR')")
    @PostMapping("/{id}/shipment")
    public ModeratorOrderResponse ship(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, @Valid @RequestBody ShipmentRequest body)
    {
        return shippingService.ship(user, id, body);
    }

    @PreAuthorize("hasRole('MODERATOR')")
    @PostMapping("/{id}/delivered")
    public ModeratorOrderResponse delivered(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id)
    {
        return shippingService.deliver(user, id);
    }

    @PreAuthorize("hasRole('MODERATOR')")
    @PostMapping("/{id}/cash-payment")
    public ModeratorOrderResponse cashPayment(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id)
    {
        return shippingService.cashPayment(user, id);
    }

    @PreAuthorize("hasRole('MODERATOR')")
    @PostMapping("/{id}/cancel")
    public ModeratorOrderResponse cancel(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, @Valid @RequestBody CancelOrderRequest body)
    {
        return shippingService.cancel(user, id, body.reason().strip());
    }
}
