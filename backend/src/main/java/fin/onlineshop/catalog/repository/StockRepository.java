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

    // Potvrda kupovine: rezervise robu samo ako je ima dovoljno. Provera i upis su jedan UPDATE,
    // pa dva kupca istovremeno ne mogu da dobiju isti poslednji komad. 0 promenjenih redova = nema robe.
    @Modifying(flushAutomatically = true)
    @Query("update Stock s set s.reserved = s.reserved + :quantity where s.product.id = :productId and s.quantity - s.reserved >= :quantity")
    int reserve(@Param("productId") Long productId, @Param("quantity") int quantity);

    // Otkazivanje ili istek rezervacije: roba se vraca u dostupnu.
    @Modifying(flushAutomatically = true)
    @Query("update Stock s set s.reserved = s.reserved - :quantity where s.product.id = :productId and s.reserved >= :quantity")
    int release(@Param("productId") Long productId, @Param("quantity") int quantity);

    // Otprema: roba fizicki izlazi iz magacina, pa se skida i sa kolicine i sa rezervacije.
    // 0 promenjenih redova = zaliha nije uskladjena (ne bi smelo da se desi; baza ima i CHECK).
    @Modifying(flushAutomatically = true)
    @Query("update Stock s set s.quantity = s.quantity - :quantity, s.reserved = s.reserved - :quantity where s.product.id = :productId and s.reserved >= :quantity and s.quantity >= :quantity")
    int ship(@Param("productId") Long productId, @Param("quantity") int quantity);

    // Odobren povracaj: roba se vraca na zalihu.
    @Modifying(flushAutomatically = true)
    @Query("update Stock s set s.quantity = s.quantity + :quantity where s.product.id = :productId")
    int restock(@Param("productId") Long productId, @Param("quantity") int quantity);

    // dostupno direktno iz baze, za poruku "nema dovoljno robe"
    @Query("select s.quantity - s.reserved from Stock s where s.product.id = :productId")
    Optional<Integer> availableOf(@Param("productId") Long productId);
}
