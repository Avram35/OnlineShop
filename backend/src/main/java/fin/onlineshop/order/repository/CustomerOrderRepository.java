package fin.onlineshop.order.repository;

import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    boolean existsByNumber(String number);

    Optional<CustomerOrder> findByNumber(String number);

    // Moje porudzbine, najnovije prve
    Page<CustomerOrder> findByUserAccountId(Long userAccountId, Pageable pageable);

    // ogranicenje otvorenih (neplacenih) porudzbina (pretnja 15 u modelu pretnji)
    long countByUserAccountIdAndStatus(Long userAccountId, OrderStatus status);

    long countByUserAccountIsNullAndCustomerEmailAndStatus(String customerEmail, OrderStatus status);

    // Zakljucan red (SELECT ... FOR UPDATE): otkazivanje, istek rezervacije i placanje
    // ne mogu istovremeno da menjaju istu porudzbinu, pa se roba ne vraca dvaput.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") Long id);

    // lista za moderatora, filter po statusu (indeks IX_CustomerOrder_Status_CreatedAt)
    Page<CustomerOrder> findByStatus(OrderStatus status, Pageable pageable);

    // Istekle rezervacije (indeks IX_CustomerOrder_Status_ReservationExpiresAt)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.status = :status and o.reservationExpiresAt < :now order by o.id")
    List<CustomerOrder> findExpiredForUpdate(@Param("status") OrderStatus status, @Param("now") LocalDateTime now);
}
