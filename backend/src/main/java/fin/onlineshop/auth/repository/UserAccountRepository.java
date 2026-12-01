package fin.onlineshop.auth.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import fin.onlineshop.auth.entity.UserAccount;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long>, JpaSpecificationExecutor<UserAccount> {

    Optional<UserAccount> findByEmail(String email);

    boolean existsByEmail(String email);

    // admin menja korisnika: red je zakljucan do kraja transakcije
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserAccount u WHERE u.id = :id")
    Optional<UserAccount> findForUpdate(@Param("id") Long id);

    // Svi aktivni administratori, zakljucani. Dva admina koja istovremeno skidaju jedan drugog
    // cekaju jedan na drugog, pa drugi vidi da je ostao samo jedan (NAL-06).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserAccount u WHERE u.role = fin.onlineshop.auth.entity.Role.ADMIN AND u.active = true AND u.deletedAt IS NULL")
    List<UserAccount> lockActiveAdmins();
}
