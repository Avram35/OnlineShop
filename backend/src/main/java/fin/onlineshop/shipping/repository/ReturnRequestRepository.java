package fin.onlineshop.shipping.repository;

import fin.onlineshop.shipping.entity.ReturnRequest;
import fin.onlineshop.shipping.entity.ReturnStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long> {

    Optional<ReturnRequest> findByOrderId(Long orderId);

    boolean existsByOrderId(Long orderId);

    boolean existsByOrderUserAccountIdAndStatusIn(Long userAccountId, Collection<ReturnStatus> statuses);

    Page<ReturnRequest> findByStatus(ReturnStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReturnRequest r where r.id = :id")
    Optional<ReturnRequest> findByIdForUpdate(@Param("id") Long id);

    @Modifying(flushAutomatically = true)
    @Query("update ReturnRequest r set r.reason = 'Obrisano' where r.order.id in (select o.id from CustomerOrder o where o.userAccount.id = :userId)")
    void anonymizeByUser(@Param("userId") Long userId);
}
