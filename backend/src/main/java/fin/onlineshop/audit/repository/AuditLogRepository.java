package fin.onlineshop.audit.repository;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @EntityGraph(attributePaths = "userAccount")
    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:action IS NULL OR a.action = :action)
              AND (:userId IS NULL OR a.userAccount.id = :userId OR a.entity = :userEntity)
            """)
    Page<AuditLog> search(@Param("action") AuditAction action, @Param("userId") Long userId, @Param("userEntity") String userEntity, Pageable pageable);

    @Modifying
    @Query(value = "DELETE FROM AuditLog WHERE CreatedAt < :before", nativeQuery = true)
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
