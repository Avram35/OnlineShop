package fin.onlineshop.order.service;

import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.auth.service.AuthService;
import fin.onlineshop.cart.entity.Cart;
import fin.onlineshop.cart.entity.CartItem;
import fin.onlineshop.cart.service.CartService;
import fin.onlineshop.catalog.entity.Product;
import fin.onlineshop.catalog.repository.StockRepository;
import fin.onlineshop.common.ApiException;
import fin.onlineshop.order.dto.CheckoutRequest;
import fin.onlineshop.order.dto.OrderCreatedResponse;
import fin.onlineshop.order.dto.OrderDetailResponse;
import fin.onlineshop.order.dto.OrderItemResponse;
import fin.onlineshop.order.dto.OrderSummary;
import fin.onlineshop.order.dto.ReturnInfo;
import fin.onlineshop.order.dto.ShipmentResponse;
import fin.onlineshop.order.dto.StatusChangeResponse;
import fin.onlineshop.order.dto.TrackRequest;
import fin.onlineshop.order.dto.UnavailableItem;
import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderItem;
import fin.onlineshop.order.entity.OrderStatus;
import fin.onlineshop.order.repository.CustomerOrderRepository;
import fin.onlineshop.shipping.repository.ReturnRequestRepository;
import fin.onlineshop.shipping.repository.ShipmentRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Potvrda kupovine, moje porudzbine i pracenje, otkazivanje, istek rezervacije.
// Placanje dolazi u sledecoj grani i koristi isti pristup porudzbini (canAccess) i istu changeStatus.
@Service
@Transactional
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    static final int MAX_OPEN_ORDERS = 3;
    private static final String NOT_FOUND = "Porudžbina ne postoji!";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CustomerOrderRepository orderRepository;
    private final CartService cartService;
    private final StockRepository stockRepository;
    private final UserAccountRepository userAccountRepository;
    private final GuestOrderAccess guestOrderAccess;
    private final ShipmentRepository shipmentRepository;
    private final ReturnRequestRepository returnRequestRepository;
    private final BigDecimal shippingFee;
    private final int reservationMinutes;

    public OrderService(CustomerOrderRepository orderRepository, CartService cartService, StockRepository stockRepository, UserAccountRepository userAccountRepository, GuestOrderAccess guestOrderAccess,
                        ShipmentRepository shipmentRepository, ReturnRequestRepository returnRequestRepository,
                        @Value("${shop.shipping-fee}") BigDecimal shippingFee, @Value("${shop.reservation-minutes}") int reservationMinutes)
    {
        this.orderRepository = orderRepository;
        this.cartService = cartService;
        this.stockRepository = stockRepository;
        this.userAccountRepository = userAccountRepository;
        this.guestOrderAccess = guestOrderAccess;
        this.shipmentRepository = shipmentRepository;
        this.returnRequestRepository = returnRequestRepository;
        this.shippingFee = shippingFee;
        this.reservationMinutes = reservationMinutes;
    }

    // ---------- potvrda kupovine  ----------

    // Jedna transakcija: ili je sve upisano (rezervacija, porudzbina, stavke, istorija, prazna korpa), ili nista (POR-06).
    public OrderCreatedResponse checkout(CurrentUser user, CheckoutRequest body, HttpServletRequest request, HttpServletResponse response)
    {
        UserAccount account = user == null ? null : userAccountRepository.getReferenceById(user.getId());
        String email = user != null ? user.getUsername() : guestEmail(body);
        if (body.recipientName().strip().length() < 2)     // isto kao CK_CustomerOrder_RecipientName (TRIM)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("recipientName", "Ime mora imati od 2 do 120 znakova!"));
        }

        long open = account != null
                ? orderRepository.countByUserAccountIdAndStatus(user.getId(), OrderStatus.CREATED)
                : orderRepository.countByUserAccountIsNullAndCustomerEmailAndStatus(email, OrderStatus.CREATED);
        if (open >= MAX_OPEN_ORDERS)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Imate previše neplaćenih porudžbina! Platite ili otkažite neku od njih.");
        }

        // 1. stavke iz korpe; cene iz baze, nikad iz zahteva
        Cart cart = cartService.currentCart(user, request, response);
        if (cart == null || cart.getItems().isEmpty())
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Korpa je prazna!");
        }
        // uvek istim redom (po proizvodu), da dve istovremene kupovine ne zakljucaju redove Stock unakrst
        List<CartItem> items = cart.getItems().stream()
                .sorted(Comparator.comparing(i -> i.getProduct().getId()))
                .toList();

        // 2. rezervacija: jedan uslovni UPDATE po stavci; skupi sve kojih nema
        List<UnavailableItem> unavailable = new ArrayList<>();
        for (CartItem item : items)
        {
            Long productId = item.getProduct().getId();
            if (stockRepository.reserve(productId, item.getQuantity()) == 0)
            {
                unavailable.add(new UnavailableItem(productId, item.getProduct().getName(), stockRepository.availableOf(productId).orElse(0)));
            }
        }
        if (!unavailable.isEmpty())
        {
            throw new OrderUnavailableException(unavailable); // rollback: ponistava i rezervacije koje su uspele
        }

        // 3. porudzbina sa kopijom naziva, cene i PDV-om
        CustomerOrder order = new CustomerOrder(newOrderNumber(), account, email, body.recipientName().strip(), body.phone().strip(), body.address().strip(),
                LocalDateTime.now().plusMinutes(reservationMinutes));
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem item : items)
        {
            Product p = item.getProduct();
            OrderItem orderItem = new OrderItem(order, p.getId(), p.getName(), p.getPrice(), p.getVatRate(), item.getQuantity());
            order.addItem(orderItem);
            subtotal = subtotal.add(orderItem.getAmount());
        }
        order.setAmounts(subtotal, shippingFee);
        order.recordCreated(account);
        orderRepository.save(order);

        // 4. prazna korpa
        cart.getItems().clear();
        cart.touch();

        // gost: porudzbina je njegova u ovoj sesiji (placanje, otkazivanje, pregled)
        if (user == null)
        {
            guestOrderAccess.grant(request, order.getId());
        }

        return new OrderCreatedResponse(order.getId(), order.getNumber(), order.getStatus(), order.getTotal(), order.getReservationExpiresAt());
    }

    private static String guestEmail(CheckoutRequest body)
    {
        if (body.email() == null || body.email().isBlank())
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("email", "Unesite email!"));
        }
        return AuthService.normalizeEmail(body.email());
    }

    // PO-YYYY-NNNN; poslednje 4 cifre su nasumicne, pa broj nije predvidiv
    private String newOrderNumber()
    {
        String number;
        do
        {
            number = "PO-%d-%04d".formatted(Year.now().getValue(), RANDOM.nextInt(10_000));
        }
        while (orderRepository.existsByNumber(number));
        return number;
    }

    // ---------- pregled ----------

    // Moje porudzbine, najnovije prve (sort iz zahteva se ne koristi)
    @Transactional(readOnly = true)
    public Page<OrderSummary> myOrders(CurrentUser user, Pageable pageable)
    {
        if (user == null)
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!");
        }
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return orderRepository.findByUserAccountId(user.getId(), newestFirst)
                .map(o -> new OrderSummary(o.getId(), o.getNumber(), o.getStatus(), o.getCreatedAt(), o.getTotal()));
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse detail(CurrentUser user, Long id, HttpServletRequest request)
    {
        CustomerOrder order = orderRepository.findById(id)
                .filter(o -> canAccess(o, user, request))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        return toDetail(order);
    }

    // Gost: broj + email. Samo porudzbine gosta; kupac sa nalogom gleda svoje posle prijave.
    // Pogresan broj i pogresan email daju istu poruku, da se ne otkrije koji brojevi postoje.
    public OrderDetailResponse track(TrackRequest body, HttpServletRequest request)
    {
        String number = body.number().strip().toUpperCase(Locale.ROOT);
        String email = AuthService.normalizeEmail(body.email());

        CustomerOrder order = orderRepository.findByNumber(number)
                .filter(o -> o.getUserAccount() == null && o.getCustomerEmail().equals(email))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Porudžbina nije pronađena. Proverite broj i email!"));

        guestOrderAccess.grant(request, order.getId());
        return toDetail(order);
    }

    // ---------- otkazivanje ----------

    public OrderDetailResponse cancel(CurrentUser user, Long id, HttpServletRequest request)
    {
        CustomerOrder order = orderRepository.findByIdForUpdate(id)
                .filter(o -> canAccess(o, user, request))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));

        if (order.getStatus() != OrderStatus.CREATED)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Porudžbina može da se otkaže samo dok čeka plaćanje!");
        }

        releaseReservation(order);
        UserAccount changedBy = user == null ? null : userAccountRepository.getReferenceById(user.getId());
        order.changeStatus(OrderStatus.CANCELLED, changedBy, "Otkazao kupac");
        return toDetail(order);
    }

    // ---------- istek rezervacije ----------

    // Neplacene porudzbine starije od 30 min: roba se vraca, status CANCELLED, u istoriji ChangedById = NULL (sistem).
    public int cancelExpiredReservations()
    {
        List<CustomerOrder> expired = orderRepository.findExpiredForUpdate(OrderStatus.CREATED, LocalDateTime.now());
        for (CustomerOrder order : expired)
        {
            releaseReservation(order);
            order.changeStatus(OrderStatus.CANCELLED, null, "Istekla rezervacija (" + reservationMinutes + " min)");
        }
        return expired.size();
    }

    private void releaseReservation(CustomerOrder order)
    {
        order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getProductId))
                .forEach(item -> {
                    if (stockRepository.release(item.getProductId(), item.getQuantity()) == 0)
                    {
                        log.warn("Rezervacija za proizvod {} u porudzbini {} nije nadjena", item.getProductId(), order.getNumber());
                    }
                });
    }

    // ---------- ko sme da vidi porudzbinu ----------

    // Kupac: samo svoje (po nalogu iz sesije). Gost: samo one koje su upisane u njegovu sesiju.
    // Tudja porudzbina izgleda isto kao nepostojeca (404), da se ne otkrije da postoji.
    public boolean canAccess(CustomerOrder order, CurrentUser user, HttpServletRequest request)
    {
        if (user != null && order.getUserAccount() != null && order.getUserAccount().getId().equals(user.getId()))
        {
            return true;
        }
        return guestOrderAccess.has(request, order.getId());
    }

    // isti JSON vraca i PaymentService posle placanja
    public OrderDetailResponse toDetail(CustomerOrder o)
    {
        List<OrderItemResponse> items = o.getItems().stream()
                .map(i -> new OrderItemResponse(i.getName(), i.getPrice(), i.getQuantity(), i.getAmount()))
                .toList();
        List<StatusChangeResponse> history = o.getHistory().stream()
                .map(h -> new StatusChangeResponse(h.getFromStatus(), h.getToStatus(), h.getChangedAt()))
                .toList();
        // ISP-02: kupac vidi kurira i broj za pracenje
        ShipmentResponse shipment = shipmentRepository.findByOrderId(o.getId())
                .map(s -> new ShipmentResponse(s.getCourier(), s.getTrackingNumber(), s.getShippedAt(), s.getDeliveredAt()))
                .orElse(null);
        ReturnInfo returnInfo = returnRequestRepository.findByOrderId(o.getId())
                .map(r -> new ReturnInfo(r.getStatus(), r.getReason(), r.getRequestedAt(), r.getProcessedAt(), r.getReceivedAt()))
                .orElse(null);
        return new OrderDetailResponse(o.getId(), o.getNumber(), o.getStatus(), o.getCreatedAt(), o.getReservationExpiresAt(),
                o.getRecipientName(), o.getPhone(), o.getShippingAddress(), o.getCustomerEmail(),
                items, o.getSubtotal(), o.getShippingFee(), o.getTotal(), shipment, returnInfo, history);
    }
}
