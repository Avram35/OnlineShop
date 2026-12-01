package fin.onlineshop.catalog.repository;

import fin.onlineshop.catalog.entity.Stock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {

    Optional<Stock> findByProductId(Long productId);

    // zalihe za celu stranicu jednim upitom (umesto po jedan upit za svaki proizvod)
    List<Stock> findByProductIdIn(Collection<Long> productIds);

    // Admin menja kolicinu. Jedan UPDATE sa uslovom, da kupovina koja bas tada rezervise robu
    // ne moze da se provuce izmedju provere i upisa. 0 promenjenih redova = nema reda ili je rezervisano vise.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Stock s set s.quantity = :quantity where s.product.id = :productId and s.reserved <= :quantity")
    int updateQuantity(@Param("productId") Long productId, @Param("quantity") int quantity);
}
