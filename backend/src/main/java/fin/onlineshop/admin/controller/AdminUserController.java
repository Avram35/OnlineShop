package fin.onlineshop.admin.controller;

import fin.onlineshop.admin.dto.AdminUserFilter;
import fin.onlineshop.admin.dto.AdminUserResponse;
import fin.onlineshop.admin.dto.RoleRequest;
import fin.onlineshop.admin.dto.UserActiveRequest;
import fin.onlineshop.admin.service.AdminUserService;
import fin.onlineshop.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Korisnici. Samo ADMIN (URL pravilo /api/admin/** i @PreAuthorize).
@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService)
    {
        this.adminUserService = adminUserService;
    }

    // ?q=&role=MODERATOR&active=true&page=0&size=20
    @GetMapping
    public PageResponse<AdminUserResponse> list(@Valid AdminUserFilter filter, @PageableDefault(size = 20) Pageable pageable)
    {
        return PageResponse.of(adminUserService.list(filter, pageable));
    }

    @PutMapping("/{id}/role")
    public AdminUserResponse changeRole(@PathVariable Long id, @Valid @RequestBody RoleRequest body)
    {
        return adminUserService.changeRole(id, body.role());
    }

    @PutMapping("/{id}/active")
    public AdminUserResponse setActive(@PathVariable Long id, @Valid @RequestBody UserActiveRequest body)
    {
        return adminUserService.setActive(id, body.active());
    }
}
