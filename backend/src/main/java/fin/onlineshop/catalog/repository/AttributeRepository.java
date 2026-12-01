package fin.onlineshop.catalog.repository;

import fin.onlineshop.catalog.entity.Attribute;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttributeRepository extends JpaRepository<Attribute, Integer> {
    boolean existsByNameAndValue(String name, String value);
    boolean existsByNameAndValueAndIdNot(String name, String value, Integer id);
}
