package fin.onlineshop.cart.repository;

import fin.onlineshop.cart.entity.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUserAccountId(Long userAccountId);

    Optional<Cart> findBySessionToken(String sessionTokenHash);

    @Modifying(flushAutomatically = true)
    @Query("delete from Cart c where c.userAccount.id = :userId")
    void deleteByUser(@Param("userId") Long userId);

    @Modifying
    @Query("delete from Cart c where c.userAccount is null and c.updatedAt < :before")
    int deleteGuestCartsUpdatedBefore(@Param("before") LocalDateTime before);
}
