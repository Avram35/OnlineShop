package fin.onlineshop.audit.service;

import fin.onlineshop.audit.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Period;

@Component
public class AuditCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(AuditCleanupJob.class);
    private static final Period KEEP = Period.of(1, 0, 1);

    private final AuditLogRepository auditLogs;

    public AuditCleanupJob(AuditLogRepository auditLogs)
    {
        this.auditLogs = auditLogs;
    }

    @Scheduled(cron = "0 45 3 * * *")
    @Transactional
    public void deleteOldRecords()
    {
        int deleted = auditLogs.deleteOlderThan(LocalDateTime.now().minus(KEEP));
        if (deleted > 0)
        {
            log.info("Obrisano starih zapisa iz evidencije: {}", deleted);
        }
    }
}
