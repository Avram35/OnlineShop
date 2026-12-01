package fin.onlineshop.catalog.service;

import fin.onlineshop.catalog.dto.AttributeGroupResponse;
import fin.onlineshop.catalog.dto.AttributeResponse;
import fin.onlineshop.catalog.dto.CategoryResponse;
import fin.onlineshop.catalog.dto.ProductDetailResponse;
import fin.onlineshop.catalog.dto.ProductFilter;
import fin.onlineshop.catalog.dto.ProductListItem;
import fin.onlineshop.catalog.entity.Attribute;
import fin.onlineshop.catalog.entity.Category;
import fin.onlineshop.catalog.entity.Product;
import fin.onlineshop.catalog.entity.Stock;
import fin.onlineshop.catalog.repository.AttributeRepository;
import fin.onlineshop.catalog.repository.CategoryRepository;
import fin.onlineshop.catalog.repository.ProductRepository;
import fin.onlineshop.catalog.repository.StockRepository;
import fin.onlineshop.common.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// Javni katalog: kategorije, karakteristike, lista sa filterima i stranica proizvoda.
@Service
@Transactional(readOnly = true)
public class CatalogService {

    // sort=name,asc | price,desc | id,desc (najnoviji); sve drugo je 400
    private static final Set<String> SORT_FIELDS = Set.of("name", "price", "id");

    private final CategoryRepository categoryRepository;
    private final AttributeRepository attributeRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;

    public CatalogService(CategoryRepository categoryRepository, AttributeRepository attributeRepository, ProductRepository productRepository, StockRepository stockRepository)
    {
        this.categoryRepository = categoryRepository;
        this.attributeRepository = attributeRepository;
        this.productRepository = productRepository;
        this.stockRepository = stockRepository;
    }

    // Stablo: kategorije na vrhu, u svakoj njene podkategorije
    public List<CategoryResponse> categoryTree()
    {
        List<Category> all = categoryRepository.findAll(Sort.by("id"));
        return childrenOf(null, all);
    }

    private List<CategoryResponse> childrenOf(Integer parentId, List<Category> all)
    {
        List<CategoryResponse> result = new ArrayList<>();
        for (Category c : all)
        {
            Integer cParent = c.getParent() == null ? null : c.getParent().getId();
            if (Objects.equals(cParent, parentId))
            {
                result.add(new CategoryResponse(c.getId(), c.getName(), childrenOf(c.getId(), all)));
            }
        }
        return result;
    }

    // Karakteristike grupisane po nazivu; vrednosti redom kako su unete (8 GB, 16 GB, 32 GB)
    public List<AttributeGroupResponse> attributeGroups()
    {
        Map<String, List<AttributeGroupResponse.Value>> groups = new LinkedHashMap<>();
        for (Attribute a : attributeRepository.findAll(Sort.by("name", "id")))
        {
            groups.computeIfAbsent(a.getName(), name -> new ArrayList<>()).add(new AttributeGroupResponse.Value(a.getId(), a.getValue()));
        }
        return groups.entrySet().stream()
                .map(e -> new AttributeGroupResponse(e.getKey(), e.getValue()))
                .toList();
    }

    public Page<ProductListItem> search(ProductFilter filter, Pageable pageable)
    {
        if (filter.minPrice() != null && filter.maxPrice() != null && filter.minPrice().compareTo(filter.maxPrice()) > 0)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("minPrice", "Najniža cena ne može biti veća od najviše!"));
        }

        Pageable sorted = withIdTiebreak(pageable);

        // kategorija ukljucuje i podkategorije (Audio = Slušalice + Zvučnici)
        Set<Integer> categoryIds = Set.of();
        if (filter.categoryId() != null)
        {
            categoryIds = descendantsOf(filter.categoryId());
            if (categoryIds.isEmpty())
            {
                return Page.empty(sorted); // nepostojeca kategorija: nema proizvoda
            }
        }

        List<List<Integer>> attributeGroups = List.of();
        if (filter.attributeIds() != null && !filter.attributeIds().isEmpty())
        {
            Set<Integer> requested = new HashSet<>(filter.attributeIds());
            List<Attribute> found = attributeRepository.findAllById(requested);
            if (found.size() != requested.size())
            {
                return Page.empty(sorted); // nepostojeca karakteristika: nema proizvoda
            }
            // unutar istog naziva "ili", izmedju razlicitih naziva "i"
            attributeGroups = List.copyOf(found.stream()
                    .collect(Collectors.groupingBy(Attribute::getName, Collectors.mapping(Attribute::getId, Collectors.toList())))
                    .values());
        }

        Page<Product> page = productRepository.findAll(ProductSpecifications.catalog(filter.q(), categoryIds, filter.minPrice(), filter.maxPrice(), attributeGroups),sorted);

        Map<Long, Integer> available = availableFor(page.getContent());
        List<ProductListItem> items = page.getContent().stream()
                .map(p -> new ProductListItem(p.getId(), p.getName(), p.getPrice(), p.getImageUrl(), available.getOrDefault(p.getId(), 0)))
                .toList();

        return new PageImpl<>(items, sorted, page.getTotalElements());
    }

    public ProductDetailResponse product(Long id)
    {
        Product p = productRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Proizvod ne postoji!"));

        int available = stockRepository.findByProductId(p.getId()).map(Stock::getAvailable).orElse(0);

        List<AttributeResponse> attributes = p.getAttributes().stream()
                .sorted(Comparator.comparing(Attribute::getName).thenComparing(Attribute::getId))
                .map(AttributeResponse::of)
                .toList();

        return new ProductDetailResponse(p.getId(), p.getCategory().getId(), p.getName(), p.getDescription(), p.getPrice(), p.getImageUrl(), available, attributes);
    }

    // Dozvoljena polja za sort + id kao drugi kljuc, da se pri istoj ceni redovi ne pojave na dve strane.
    // Koristi ga i AdminCatalogService (isti paket).
    static Pageable withIdTiebreak(Pageable pageable)
    {
        for (Sort.Order order : pageable.getSort())
        {
            if (!SORT_FIELDS.contains(order.getProperty()))
            {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Neispravno sortiranje! Dozvoljeno: name, price, id.");
            }
        }
        Sort sort = pageable.getSort();
        if (sort.getOrderFor("id") == null)
        {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    // izabrana kategorija + deca, deca dece...; prazno ako kategorija ne postoji
    private Set<Integer> descendantsOf(Integer categoryId)
    {
        List<Category> all = categoryRepository.findAll();
        Set<Integer> result = new HashSet<>();

        if (all.stream().noneMatch(c -> c.getId().equals(categoryId)))
        {
            return result;
        }

        result.add(categoryId);
        boolean added = true;

        while (added)
        {
            added = false;
            for (Category c : all)
            {
                if (c.getParent() != null && result.contains(c.getParent().getId()) && result.add(c.getId()))
                {
                    added = true;
                }
            }
        }
        return result;
    }

    // zalihe za celu stranicu jednim upitom; proizvod bez reda u Stock = 0
    private Map<Long, Integer> availableFor(List<Product> products)
    {
        List<Long> ids = products.stream().map(Product::getId).toList();
        if (ids.isEmpty())
        {
            return Map.of();
        }
        return stockRepository.findByProductIdIn(ids).stream()
                .collect(Collectors.toMap(s -> s.getProduct().getId(), Stock::getAvailable));
    }
}
