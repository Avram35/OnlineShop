package fin.onlineshop.auth.repository;

import fin.onlineshop.auth.entity.BackupCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface BackupCodeRepository extends JpaRepository<BackupCode, Long> {

    long countByUserAccountIdAndUsedAtIsNull(Long userAccountId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM BackupCode b WHERE b.userAccount.id = :userId")
    void deleteByUser(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE BackupCode b SET b.usedAt = :now WHERE b.userAccount.id = :userId AND b.codeHash = :codeHash AND b.usedAt IS NULL")
    int use(@Param("userId") Long userId, @Param("codeHash") String codeHash, @Param("now") LocalDateTime now);
}
