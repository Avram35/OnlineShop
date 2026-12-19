package fin.onlineshop.payment.repository;

import fin.onlineshop.payment.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // PLA-04: ista oznaka transakcije drugi put se ne obradjuje
    boolean existsByTransactionId(String transactionId);

    // zastita od probanja ukradenih kartica preko nase prodavnice (card testing)
    long countByOrderIdAndSuccessfulFalse(Long orderId);

    // uspesna placanja za stranicu porudzbina, jednim upitom (lista za moderatora)
    List<Payment> findByOrderIdInAndSuccessfulTrue(Collection<Long> orderIds);

    // Uspesno placanje porudzbine, zakljucano: refundacija sabira postojece povracaje i upisuje novi (PLA-05),
    // pa dva istovremena povracaja ne mogu zajedno da predju uplaceni iznos.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.order.id = :orderId and p.successful = true order by p.id")
    List<Payment> findSuccessfulForUpdate(@Param("orderId") Long orderId);
}
