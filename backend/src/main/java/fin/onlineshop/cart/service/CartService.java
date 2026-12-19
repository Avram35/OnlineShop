package fin.onlineshop.cart.service;

import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.cart.dto.CartItemResponse;
import fin.onlineshop.cart.dto.CartResponse;
import fin.onlineshop.cart.entity.Cart;
import fin.onlineshop.cart.entity.CartItem;
import fin.onlineshop.cart.repository.CartRepository;
import fin.onlineshop.catalog.entity.Product;
import fin.onlineshop.catalog.entity.Stock;
import fin.onlineshop.catalog.repository.ProductRepository;
import fin.onlineshop.catalog.repository.StockRepository;
import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Korpa gosta i kupca i spajanje posle prijave.
// Ciju korpu menjamo odredjuje samo server: nalog iz sesije ili token iz kolacica, nikad ID iz zahteva.
@Service
@Transactional
public class CartService {

    static final int MAX_QUANTITY = 99;
    static final int MAX_ITEMS = 50;

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final UserAccountRepository userAccountRepository;
    private final GuestCartCookie guestCartCookie;
    private final BigDecimal shippingFee;

    public CartService(CartRepository cartRepository, ProductRepository productRepository, StockRepository stockRepository, UserAccountRepository userAccountRepository, GuestCartCookie guestCartCookie, @Value("${shop.shipping-fee}") BigDecimal shippingFee)
    {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.stockRepository = stockRepository;
        this.userAccountRepository = userAccountRepository;
        this.guestCartCookie = guestCartCookie;
        this.shippingFee = shippingFee;
    }

    public CartResponse view(CurrentUser user, HttpServletRequest request, HttpServletResponse response)
    {
        return toResponse(find(user, request, response));
    }

    // Za potvrdu kupovine (OrderService): korpa trenutnog korisnika, ili null ako je nema.
    // Ista pravila kao svuda: spajanje posle prijave, neaktivni proizvodi ispadaju.
    public Cart currentCart(CurrentUser user, HttpServletRequest request, HttpServletResponse response)
    {
        return find(user, request, response);
    }

    // isti proizvod drugi put: uveca se kolicina (POR-01)
    public CartResponse add(CurrentUser user, Long productId, int quantity, HttpServletRequest request, HttpServletResponse response)
    {
        Product product = productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Proizvod ne postoji!"));

        Cart cart = findOrCreate(user, request, response);
        CartItem item = cart.getItems().stream()
                .filter(i -> i.getProduct().getId().equals(productId))
                .findFirst().orElse(null);

        int current = item == null ? 0 : item.getQuantity();
        checkQuantity(product, current + quantity, current);

        if (item == null)
        {
            if (cart.getItems().size() >= MAX_ITEMS)
            {
                throw new ApiException(HttpStatus.CONFLICT, "Korpa je puna! Najviše " + MAX_ITEMS + " različitih proizvoda.");
            }
            cart.getItems().add(new CartItem(cart, product, quantity));
        }
        else
        {
            item.setQuantity(current + quantity);
        }
        cart.touch();
        cartRepository.saveAndFlush(cart); // da nova stavka dobije id pre odgovora
        return toResponse(cart);
    }

    public CartResponse update(CurrentUser user, Long itemId, int quantity, HttpServletRequest request, HttpServletResponse response)
    {
        Cart cart = find(user, request, response);
        CartItem item = itemOf(cart, itemId);
        checkQuantity(item.getProduct(), quantity, item.getQuantity());
        item.setQuantity(quantity);
        cart.touch();
        return toResponse(cart);
    }

    public CartResponse remove(CurrentUser user, Long itemId, HttpServletRequest request, HttpServletResponse response)
    {
        Cart cart = find(user, request, response);
        CartItem item = itemOf(cart, itemId); // prvo provera (404 i kad korpe nema), pa tek onda brisanje
        cart.getItems().remove(item);
        cart.touch();
        return toResponse(cart);
    }

    // ---------- cija je korpa ----------

    // Korpa trenutnog korisnika ili null ako je jos nema. Ne pravi novu.
    // Ako je prijavljen, a ima i kolacic gosta: korpe se spajaju i kolacic se brise (POR-03).
    private Cart find(CurrentUser user, HttpServletRequest request, HttpServletResponse response)
    {
        String token = guestCartCookie.read(request);
        Cart guest = token == null ? null : cartRepository.findBySessionToken(GuestCartCookie.hash(token)).orElse(null);

        Cart cart;
        if (user == null)
        {
            cart = guest;
        }
        else
        {
            cart = cartRepository.findByUserAccountId(user.getId()).orElse(null);
            if (token != null)
            {
                guestCartCookie.clear(response);
            }
            if (guest != null)
            {
                cart = merge(guest, cart, user);
            }
        }

        if (cart != null)
        {
            // deaktiviran proizvod (KAT-06) vise ne moze da se kupi, pa ispada iz korpe
            cart.getItems().removeIf(i -> !i.getProduct().isActive());
        }
        return cart;
    }

    private Cart findOrCreate(CurrentUser user, HttpServletRequest request, HttpServletResponse response)
    {
        Cart cart = find(user, request, response);
        if (cart != null)
        {
            return cart;
        }
        if (user != null)
        {
            cart = Cart.forUser(userAccountRepository.getReferenceById(user.getId()));
        }
        else
        {
            cart = Cart.forGuest(GuestCartCookie.hash(guestCartCookie.issue(response)));
        }
        return cartRepository.save(cart);
    }

    // POR-03: stavke gosta prelaze u korpu naloga; isti proizvod -> kolicine se saberu (najvise 99)
    private Cart merge(Cart guest, Cart own, CurrentUser user)
    {
        if (own == null)
        {
            guest.assignTo(userAccountRepository.getReferenceById(user.getId()));
            guest.touch();
            return guest;
        }

        for (CartItem guestItem : guest.getItems())
        {
            CartItem same = own.getItems().stream()
                    .filter(i -> i.getProduct().getId().equals(guestItem.getProduct().getId()))
                    .findFirst().orElse(null);
            if (same != null)
            {
                same.setQuantity(Math.min(MAX_QUANTITY, same.getQuantity() + guestItem.getQuantity()));
            }
            else if (own.getItems().size() < MAX_ITEMS)
            {
                own.getItems().add(new CartItem(own, guestItem.getProduct(), guestItem.getQuantity()));
            }
        }
        own.touch();
        cartRepository.delete(guest);
        cartRepository.flush();
        return own;
    }

    // ---------- pravila ----------

    // Vise nego sto ima na stanju ne moze; smanjivanje uvek moze (da kupac sam uskladi korpu kad zaliha padne).
    private void checkQuantity(Product product, int quantity, int current)
    {
        if (quantity > MAX_QUANTITY)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("quantity", "Najviše " + MAX_QUANTITY + " komada!"));
        }
        if (quantity <= current)
        {
            return;
        }
        int available = stockRepository.findByProductId(product.getId()).map(Stock::getAvailable).orElse(0);
        if (quantity > available)
        {
            throw new ApiException(HttpStatus.CONFLICT, available == 0
                    ? "Proizvoda trenutno nema na stanju!"
                    : "Na stanju je samo " + available + " kom.!");
        }
    }

    // stavka mora biti u korpi ovog korisnika; tudja stavka izgleda isto kao nepostojeca (bez IDOR-a)
    private CartItem itemOf(Cart cart, Long itemId)
    {
        if (cart == null)
        {
            throw new ApiException(HttpStatus.NOT_FOUND, "Stavka ne postoji u korpi!");
        }
        return cart.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stavka ne postoji u korpi!"));
    }

    // ---------- JSON ----------

    // Cene i iznosi uvek iz baze (POR-05); dostupno za sve stavke jednim upitom
    private CartResponse toResponse(Cart cart)
    {
        if (cart == null || cart.getItems().isEmpty())
        {
            return new CartResponse(List.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        List<Long> productIds = cart.getItems().stream().map(i -> i.getProduct().getId()).toList();
        Map<Long, Integer> available = stockRepository.findByProductIdIn(productIds).stream()
                .collect(Collectors.toMap(s -> s.getProduct().getId(), Stock::getAvailable));

        BigDecimal subtotal = BigDecimal.ZERO;
        List<CartItemResponse> items = new ArrayList<>();
        for (CartItem i : cart.getItems())
        {
            Product p = i.getProduct();
            BigDecimal amount = p.getPrice().multiply(BigDecimal.valueOf(i.getQuantity()));
            subtotal = subtotal.add(amount);
            items.add(new CartItemResponse(i.getId(), p.getId(), p.getName(), p.getImageUrl(), p.getPrice(), i.getQuantity(), available.getOrDefault(p.getId(), 0), amount));
        }
        return new CartResponse(items, subtotal, shippingFee, subtotal.add(shippingFee));
    }
}
