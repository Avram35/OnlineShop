package fin.onlineshop.order.repository;

import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    boolean existsByNumber(String number);

    Optional<CustomerOrder> findByNumber(String number);

    Page<CustomerOrder> findByUserAccountId(Long userAccountId, Pageable pageable);

    long countByUserAccountIdAndStatus(Long userAccountId, OrderStatus status);

    boolean existsByUserAccountIdAndStatusIn(Long userAccountId, Collection<OrderStatus> statuses);

    long countByUserAccountIsNullAndCustomerEmailAndStatus(String customerEmail, OrderStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") Long id);

    Page<CustomerOrder> findByStatus(OrderStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.status = :status and o.reservationExpiresAt < :now order by o.id")
    List<CustomerOrder> findExpiredForUpdate(@Param("status") OrderStatus status, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update CustomerOrder o
            set o.customerEmail = :email, o.recipientName = 'Obrisan korisnik', o.phone = '000000', o.shippingAddress = 'Obrisano'
            where o.userAccount.id = :userId
            """)
    void anonymizeByUser(@Param("userId") Long userId, @Param("email") String email);

    @Modifying(flushAutomatically = true)
    @Query("""
            update OrderStatusHistory h
            set h.comment = 'Otkazala prodavnica'
            where h.fromStatus = OrderStatus.PROCESSING and h.toStatus = OrderStatus.CANCELLED
              and h.order.id in (select o.id from CustomerOrder o where o.userAccount.id = :userId)
            """)
    void clearCancelReasonsByUser(@Param("userId") Long userId);
}
