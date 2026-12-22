package fin.onlineshop.audit.controller;

import fin.onlineshop.audit.dto.AuditLogResponse;
import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.common.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/admin/audit-log")
public class AdminAuditLogController {

    private final AuditService auditService;

    public AdminAuditLogController(AuditService auditService)
    {
        this.auditService = auditService;
    }

    @GetMapping
    public PageResponse<AuditLogResponse> list(@RequestParam(required = false) AuditAction action, @RequestParam(required = false) Long userId,
                                               @PageableDefault(size = 20) Pageable pageable)
    {
        return PageResponse.of(auditService.list(action, userId, pageable));
    }
}
