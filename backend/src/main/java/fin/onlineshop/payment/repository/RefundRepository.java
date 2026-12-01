package fin.onlineshop.payment.repository;

import fin.onlineshop.payment.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    // PLA-05: koliko je vec vraceno za ovo placanje
    @Query("select coalesce(sum(r.amount), 0) from Refund r where r.payment.id = :paymentId")
    BigDecimal sumByPaymentId(@Param("paymentId") Long paymentId);
}
