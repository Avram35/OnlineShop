package fin.onlineshop.catalog.service;

import fin.onlineshop.catalog.entity.Attribute;
import fin.onlineshop.catalog.entity.Product;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

// Pravi WHERE za listu kataloga. Sve vrednosti idu kao parametri upita, nikad spojene u SQL.
public final class ProductSpecifications {

    private ProductSpecifications()
    {
    }

    // categoryIds: izabrana kategorija i sve njene podkategorije (prazno = bez filtera)
    // attributeGroups: jedna grupa po nazivu karakteristike; unutar grupe "ili", izmedju grupa "i"
    public static Specification<Product> catalog(String q, Collection<Integer> categoryIds, BigDecimal minPrice, BigDecimal maxPrice, List<List<Integer>> attributeGroups)
    {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();

            where.add(cb.isTrue(root.get("active"))); //neaktivni se ne prikazuju

            if (q != null && !q.isBlank()) //pretraga po nazivu
            {
                String pattern = "%" + escapeLike(q.trim().toLowerCase()) + "%";
                where.add(cb.like(cb.lower(root.get("name")), pattern, '\\'));
            }

            if (!categoryIds.isEmpty())
            {
                where.add(root.get("category").get("id").in(categoryIds));
            }

            if (minPrice != null)
            {
                where.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            }
            if (maxPrice != null)
            {
                where.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            }

            // EXISTS (SELECT 1 FROM ProductAttribute pa WHERE pa.ProductId = p.Id AND pa.AttributeId IN (...))
            for (List<Integer> group : attributeGroups)
            {
                Subquery<Integer> sub = query.subquery(Integer.class);
                Root<Product> same = sub.correlate(root);
                Join<Product, Attribute> attribute = same.join("attributes");
                sub.select(cb.literal(1)).where(attribute.get("id").in(group));
                where.add(cb.exists(sub));
            }

            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    // Lista za admina: vidi i neaktivne. active = null znaci i aktivne i neaktivne.
    public static Specification<Product> admin(String q, Integer categoryId, Boolean active)
    {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();

            if (q != null && !q.isBlank())
            {
                String pattern = "%" + escapeLike(q.trim().toLowerCase()) + "%";
                where.add(cb.like(cb.lower(root.get("name")), pattern, '\\'));
            }

            if (categoryId != null)
            {
                where.add(cb.equal(root.get("category").get("id"), categoryId));
            }

            if (active != null)
            {
                where.add(cb.equal(root.get("active"), active));
            }

            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    // % i _ u pretrazi su obicni znakovi
    private static String escapeLike(String text)
    {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
