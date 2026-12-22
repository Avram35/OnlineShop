package fin.onlineshop.audit.service;

import fin.onlineshop.audit.dto.AuditLogResponse;
import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.entity.AuditLog;
import fin.onlineshop.audit.repository.AuditLogRepository;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Service
@Transactional
public class AuditService {

    private final AuditLogRepository auditLogs;
    private final UserAccountRepository users;
    private final JsonMapper json;

    public AuditService(AuditLogRepository auditLogs, UserAccountRepository users, JsonMapper json)
    {
        this.auditLogs = auditLogs;
        this.users = users;
        this.json = json;
    }

    public static String user(Long id)
    {
        return "UserAccount#" + id;
    }

    public void record(AuditAction action, String entity)
    {
        save(action, entity, null, null);
    }

    public void recordChange(AuditAction action, String entity, Object before, Object after)
    {
        Map<String, Object> oldFields = fields(before);
        Map<String, Object> newFields = fields(after);
        newFields.entrySet().removeIf(e -> oldFields.containsKey(e.getKey()) && same(oldFields.get(e.getKey()), e.getValue()));
        if (newFields.isEmpty())
        {
            return;
        }
        oldFields.keySet().retainAll(newFields.keySet());
        save(action, entity, before == null ? null : json.writeValueAsString(oldFields), json.writeValueAsString(newFields));
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> list(AuditAction action, Long userId, Pageable pageable)
    {
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
        return auditLogs.search(action, userId, user(userId), newestFirst).map(AuditLogResponse::of);
    }

    private void save(AuditAction action, String entity, String oldValue, String newValue)
    {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long actorId = authentication != null && authentication.getPrincipal() instanceof CurrentUser current ? current.getId() : null;
        auditLogs.save(new AuditLog(actorId == null ? null : users.getReferenceById(actorId), action, entity, oldValue, newValue, ipAddress()));
    }

    private static String ipAddress()
    {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes ? attributes.getRequest().getRemoteAddr() : null;
    }

    private Map<String, Object> fields(Object value)
    {
        return value == null ? new LinkedHashMap<>() : json.convertValue(value, new TypeReference<LinkedHashMap<String, Object>>() { });
    }

    private static boolean same(Object a, Object b)
    {
        if (a instanceof Number && b instanceof Number)
        {
            return new BigDecimal(a.toString()).compareTo(new BigDecimal(b.toString())) == 0;
        }
        return Objects.equals(a, b);
    }
}
