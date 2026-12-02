package fin.onlineshop.catalog.repository;

import fin.onlineshop.catalog.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

// JpaSpecificationExecutor daje findAll(spec, pageable): filteri + LIMIT/OFFSET + COUNT za ukupan broj.
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndActiveTrue(Long id);

    // dve istovremene promene slike istog proizvoda: druga ceka prvu, pa nijedan fajl ne ostane bez proizvoda
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findForUpdate(@Param("id") Long id);
}
