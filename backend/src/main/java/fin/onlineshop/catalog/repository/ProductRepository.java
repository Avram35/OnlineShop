package fin.onlineshop.catalog.repository;

import fin.onlineshop.catalog.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

// JpaSpecificationExecutor daje findAll(spec, pageable): filteri + LIMIT/OFFSET + COUNT za ukupan broj.
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndActiveTrue(Long id);
}
