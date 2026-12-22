package fin.onlineshop.audit.dto;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.entity.AuditLog;

import java.time.LocalDateTime;

public record AuditLogResponse(Long id, LocalDateTime createdAt, AuditAction action, Long userId, String userEmail, String entity, String oldValue, String newValue, String ipAddress) {

    public static AuditLogResponse of(AuditLog a)
    {
        return new AuditLogResponse(a.getId(), a.getCreatedAt(), a.getAction(),
                a.getUserAccount() == null ? null : a.getUserAccount().getId(),
                a.getUserAccount() == null ? null : a.getUserAccount().getEmail(),
                a.getEntity(), a.getOldValue(), a.getNewValue(), a.getIpAddress());
    }
}
