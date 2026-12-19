package fin.onlineshop.shipping.controller;

import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.PageResponse;
import fin.onlineshop.shipping.dto.ReturnResponse;
import fin.onlineshop.shipping.entity.ReturnStatus;
import fin.onlineshop.shipping.service.ReturnService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Zahtevi za povracaj. Pregled: moderator i admin; odluka: samo moderator.
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
@RestController
@RequestMapping("/api/moderator/returns")
public class ModeratorReturnController {

    private final ReturnService returnService;

    public ModeratorReturnController(ReturnService returnService)
    {
        this.returnService = returnService;
    }

    // ?status=REQUESTED&page=0&size=20, najstariji prvi
    @GetMapping
    public PageResponse<ReturnResponse> list(@RequestParam(required = false) ReturnStatus status, @PageableDefault(size = 20) Pageable pageable)
    {
        return PageResponse.of(returnService.list(status, pageable));
    }

    @PreAuthorize("hasRole('MODERATOR')")
    @PostMapping("/{id}/approve")
    public ReturnResponse approve(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id)
    {
        return returnService.approve(user, id);
    }

    // roba iz odobrenog povracaja stigla: zaliha, refundacija, porudzbina RETURNED
    @PreAuthorize("hasRole('MODERATOR')")
    @PostMapping("/{id}/received")
    public ReturnResponse received(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id)
    {
        return returnService.received(user, id);
    }

    @PreAuthorize("hasRole('MODERATOR')")
    @PostMapping("/{id}/reject")
    public ReturnResponse reject(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id)
    {
        return returnService.reject(user, id);
    }
}
