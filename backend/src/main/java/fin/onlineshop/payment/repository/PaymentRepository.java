package fin.onlineshop.payment.repository;

import fin.onlineshop.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // ista oznaka transakcije drugi put se ne obradjuje
    boolean existsByTransactionId(String transactionId);

    // zastita od probanja ukradenih kartica preko nase prodavnice (card testing)
    long countByOrderIdAndSuccessfulFalse(Long orderId);
}
