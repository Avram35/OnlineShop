package fin.onlineshop.catalog.repository;

import fin.onlineshop.catalog.entity.Stock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {

    Optional<Stock> findByProductId(Long productId);

    // zalihe za celu stranicu jednim upitom (umesto po jedan upit za svaki proizvod)
    List<Stock> findByProductIdIn(Collection<Long> productIds);
}
