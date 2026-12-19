package fin.onlineshop.auth.repository;

import fin.onlineshop.auth.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    // zakljucan red: dva istovremena zahteva sa istim linkom ne mogu oba da promene lozinku
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PasswordResetToken t JOIN FETCH t.userAccount WHERE t.tokenHash = :tokenHash")
    Optional<PasswordResetToken> findForUpdate(@Param("tokenHash") String tokenHash);

    // stari linkovi korisnika prestaju da vaze (novi zahtev, promenjena lozinka)
    @Modifying
    @Query("DELETE FROM PasswordResetToken t WHERE t.userAccount.id = :userId")
    int deleteByUser(@Param("userId") Long userId);
}
