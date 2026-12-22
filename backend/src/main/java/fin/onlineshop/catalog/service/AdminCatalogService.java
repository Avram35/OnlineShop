package fin.onlineshop.catalog.service;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.catalog.dto.AttributeResponse;
import fin.onlineshop.catalog.dto.admin.AdminCategoryResponse;
import fin.onlineshop.catalog.dto.admin.AdminProductFilter;
import fin.onlineshop.catalog.dto.admin.AdminProductListItem;
import fin.onlineshop.catalog.dto.admin.AdminProductResponse;
import fin.onlineshop.catalog.dto.admin.AttributeRequest;
import fin.onlineshop.catalog.dto.admin.CategoryRequest;
import fin.onlineshop.catalog.dto.admin.ProductRequest;
import fin.onlineshop.catalog.dto.admin.StockResponse;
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
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class AdminCatalogService {

    private static final BigDecimal DEFAULT_VAT_RATE = new BigDecimal("20.00");

    private final CategoryRepository categoryRepository;
    private final AttributeRepository attributeRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final ProductImageStorage imageStorage;
    private final AuditService audit;

    public AdminCatalogService(CategoryRepository categoryRepository, AttributeRepository attributeRepository, ProductRepository productRepository, StockRepository stockRepository,
                               ProductImageStorage imageStorage, AuditService audit)
    {
        this.audit = audit;
        this.imageStorage = imageStorage;
        this.categoryRepository = categoryRepository;
        this.attributeRepository = attributeRepository;
        this.productRepository = productRepository;
        this.stockRepository = stockRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminProductListItem> products(AdminProductFilter filter, Pageable pageable)
    {
        Pageable sorted = CatalogService.withIdTiebreak(pageable);
        Page<Product> page = productRepository.findAll(ProductSpecifications.admin(filter.q(), filter.categoryId(), filter.active()), sorted);

        List<Long> ids = page.getContent().stream().map(Product::getId).toList();
        Map<Long, Stock> stock = ids.isEmpty() ? Map.of() : stockRepository.findByProductIdIn(ids).stream()
                .collect(Collectors.toMap(s -> s.getProduct().getId(), Function.identity()));

        List<AdminProductListItem> items = page.getContent().stream()
                .map(p -> {
                    Stock s = stock.get(p.getId());
                    int quantity = s == null ? 0 : s.getQuantity();
                    int reserved = s == null ? 0 : s.getReserved();
                    return new AdminProductListItem(p.getId(), p.getName(), p.getCategory().getId(), p.getPrice(), p.isActive(), quantity, reserved, quantity - reserved);
                })
                .toList();

        return new PageImpl<>(items, sorted, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public AdminProductResponse product(Long id)
    {
        return toResponse(findProduct(id));
    }

    public AdminProductResponse createProduct(ProductRequest body)
    {
        Product product = new Product(findCategoryForField(body.categoryId()), body.name().strip(), body.price());
        fill(product, body);
        productRepository.save(product);

        stockRepository.save(new Stock(product, 0));

        return productChanged(AuditAction.PRODUCT_CREATED, null, product);
    }

    public AdminProductResponse updateProduct(Long id, ProductRequest body)
    {
        Product product = findProduct(id);
        AdminProductResponse before = toResponse(product);
        product.setCategory(findCategoryForField(body.categoryId()));
        product.setName(body.name().strip());
        product.setPrice(body.price());
        fill(product, body);
        return productChanged(AuditAction.PRODUCT_UPDATED, before, product);
    }

    public AdminProductResponse setActive(Long id, boolean active)
    {
        Product product = findProduct(id);
        AdminProductResponse before = toResponse(product);
        product.setActive(active);
        return productChanged(AuditAction.PRODUCT_UPDATED, before, product);
    }

    public AdminProductResponse uploadImage(Long id, MultipartFile file)
    {
        Product product = lockProduct(id);
        String oldUrl = product.getImageUrl();
        String newName = imageStorage.save(file);
        afterTransaction(() -> imageStorage.deleteByUrl(oldUrl), () -> imageStorage.delete(newName));

        AdminProductResponse before = toResponse(product);
        product.setImageUrl(ProductImageStorage.URL_PREFIX + newName);
        return productChanged(AuditAction.PRODUCT_UPDATED, before, product);
    }

    public AdminProductResponse deleteImage(Long id)
    {
        Product product = lockProduct(id);
        String oldUrl = product.getImageUrl();
        afterTransaction(() -> imageStorage.deleteByUrl(oldUrl), () -> { });

        AdminProductResponse before = toResponse(product);
        product.setImageUrl(null);
        return productChanged(AuditAction.PRODUCT_UPDATED, before, product);
    }

    private Product lockProduct(Long id)
    {
        return productRepository.findForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Proizvod ne postoji!"));
    }

    private static void afterTransaction(Runnable onCommit, Runnable onRollback)
    {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status)
            {
                (status == STATUS_COMMITTED ? onCommit : onRollback).run();
            }
        });
    }

    private void fill(Product product, ProductRequest body)
    {
        product.setDescription(blankToNull(body.description()));
        product.setVatRate(body.vatRate() == null ? DEFAULT_VAT_RATE : body.vatRate());

        Set<Integer> requested = body.attributeIds() == null ? Set.of() : new HashSet<>(body.attributeIds());
        List<Attribute> attributes = attributeRepository.findAllById(requested);
        if (attributes.size() != requested.size())
        {
            throw badField("attributeIds", "Karakteristika ne postoji!");
        }
        product.getAttributes().clear();
        product.getAttributes().addAll(attributes);
    }

    public StockResponse setStock(Long productId, int quantity)
    {
        Product product = findProduct(productId);
        Integer before = stockRepository.findByProductId(productId).map(Stock::getQuantity).orElse(null);

        if (stockRepository.updateQuantity(productId, quantity) == 0)
        {
            Stock stock = stockRepository.findByProductId(productId).orElse(null);
            if (stock != null)
            {
                throw new ApiException(HttpStatus.CONFLICT, "Količina ne može biti manja od rezervisane (" + stock.getReserved() + ")!");
            }
            stockRepository.save(new Stock(product, quantity));
        }

        Stock stock = stockRepository.findByProductId(productId).orElseThrow();
        audit.recordChange(AuditAction.STOCK_CHANGED, "Product#" + productId, before == null ? null : Map.of("quantity", before), Map.of("quantity", quantity));
        return StockResponse.of(productId, stock);
    }

    public AdminCategoryResponse createCategory(CategoryRequest body)
    {
        Category parent = findParent(body.parentId());
        Category category = categoryRepository.save(new Category(body.name().strip(), parent));
        AdminCategoryResponse created = AdminCategoryResponse.of(category);
        audit.recordChange(AuditAction.CATEGORY_CREATED, "Category#" + created.id(), null, created);
        return created;
    }

    public AdminCategoryResponse updateCategory(Integer id, CategoryRequest body)
    {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Kategorija ne postoji!"));
        Category parent = findParent(body.parentId());

        for (Category c = parent; c != null; c = c.getParent())
        {
            if (c.getId().equals(category.getId()))
            {
                throw badField("parentId", "Kategorija ne može biti u sopstvenoj podkategoriji!");
            }
        }

        AdminCategoryResponse before = AdminCategoryResponse.of(category);
        category.setName(body.name().strip());
        category.setParent(parent);
        AdminCategoryResponse after = AdminCategoryResponse.of(category);
        audit.recordChange(AuditAction.CATEGORY_UPDATED, "Category#" + id, before, after);
        return after;
    }

    private Category findParent(Integer parentId)
    {
        if (parentId == null)
        {
            return null;
        }
        return categoryRepository.findById(parentId).orElseThrow(() -> badField("parentId", "Kategorija ne postoji!"));
    }

    public AttributeResponse createAttribute(AttributeRequest body)
    {
        String name = body.name().strip();
        String value = body.value().strip();
        if (attributeRepository.existsByNameAndValue(name, value))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Karakteristika već postoji!");
        }
        AttributeResponse created = AttributeResponse.of(attributeRepository.save(new Attribute(name, value)));
        audit.recordChange(AuditAction.ATTRIBUTE_CREATED, "Attribute#" + created.id(), null, created);
        return created;
    }

    public AttributeResponse updateAttribute(Integer id, AttributeRequest body)
    {
        Attribute attribute = attributeRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Karakteristika ne postoji!"));
        String name = body.name().strip();
        String value = body.value().strip();
        if (attributeRepository.existsByNameAndValueAndIdNot(name, value, id))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Karakteristika već postoji!");
        }
        AttributeResponse before = AttributeResponse.of(attribute);
        attribute.setName(name);
        attribute.setValue(value);
        AttributeResponse after = AttributeResponse.of(attribute);
        audit.recordChange(AuditAction.ATTRIBUTE_UPDATED, "Attribute#" + id, before, after);
        return after;
    }

    private AdminProductResponse productChanged(AuditAction action, AdminProductResponse before, Product product)
    {
        AdminProductResponse after = toResponse(product);
        audit.recordChange(action, "Product#" + product.getId(), before, after);
        return after;
    }

    private Product findProduct(Long id)
    {
        return productRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Proizvod ne postoji!"));
    }

    private Category findCategoryForField(Integer categoryId)
    {
        return categoryRepository.findById(categoryId).orElseThrow(() -> badField("categoryId", "Kategorija ne postoji!"));
    }

    private AdminProductResponse toResponse(Product p)
    {
        Stock stock = stockRepository.findByProductId(p.getId()).orElse(null);
        int quantity = stock == null ? 0 : stock.getQuantity();
        int reserved = stock == null ? 0 : stock.getReserved();

        List<AttributeResponse> attributes = p.getAttributes().stream()
                .sorted(Comparator.comparing(Attribute::getName).thenComparing(Attribute::getId))
                .map(AttributeResponse::of)
                .toList();

        return new AdminProductResponse(p.getId(), p.getCategory().getId(), p.getName(), p.getDescription(), p.getPrice(), p.getVatRate(), p.getImageUrl(), p.isActive(), quantity, reserved, quantity - reserved, attributes);
    }

    private static ApiException badField(String field, String message)
    {
        return new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of(field, message));
    }

    private static String blankToNull(String text)
    {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
