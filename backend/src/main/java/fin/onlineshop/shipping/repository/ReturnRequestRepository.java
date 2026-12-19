package fin.onlineshop.shipping.repository;

import fin.onlineshop.shipping.entity.ReturnRequest;
import fin.onlineshop.shipping.entity.ReturnStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long> {

    Optional<ReturnRequest> findByOrderId(Long orderId);

    boolean existsByOrderId(Long orderId);

    // lista za moderatora (indeks IX_ReturnRequest_Status_RequestedAt)
    Page<ReturnRequest> findByStatus(ReturnStatus status, Pageable pageable);

    // dva moderatora ne mogu istovremeno da odluce o istom zahtevu
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReturnRequest r where r.id = :id")
    Optional<ReturnRequest> findByIdForUpdate(@Param("id") Long id);
}
