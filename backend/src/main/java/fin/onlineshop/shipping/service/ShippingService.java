package fin.onlineshop.shipping.service;

import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.catalog.repository.StockRepository;
import fin.onlineshop.common.ApiException;
import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderItem;
import fin.onlineshop.order.entity.OrderStatus;
import fin.onlineshop.order.repository.CustomerOrderRepository;
import fin.onlineshop.order.service.OrderService;
import fin.onlineshop.payment.entity.Payment;
import fin.onlineshop.payment.entity.PaymentMethod;
import fin.onlineshop.payment.repository.PaymentRepository;
import fin.onlineshop.payment.repository.RefundRepository;
import fin.onlineshop.shipping.dto.ModeratorOrderItem;
import fin.onlineshop.shipping.dto.ModeratorOrderResponse;
import fin.onlineshop.shipping.dto.ShipmentRequest;
import fin.onlineshop.shipping.entity.Shipment;
import fin.onlineshop.shipping.repository.ShipmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// Moderator obradjuje porudzbine: lista, detalji, otprema, isporuka, upis uplate kod pouzeca.
// Svaka akcija zakljuca porudzbinu (FOR UPDATE) i menja status samo kroz CustomerOrder.changeStatus.
@Service
@Transactional
public class ShippingService {

    private static final Set<OrderStatus> AFTER_PAYMENT = Set.of(OrderStatus.PROCESSING, OrderStatus.SHIPPED, OrderStatus.DELIVERED, OrderStatus.RETURNED);

    private final CustomerOrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final StockRepository stockRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrderService orderService;

    public ShippingService(CustomerOrderRepository orderRepository, ShipmentRepository shipmentRepository, PaymentRepository paymentRepository, RefundRepository refundRepository,
                           StockRepository stockRepository, UserAccountRepository userAccountRepository, OrderService orderService)
    {
        this.orderRepository = orderRepository;
        this.shipmentRepository = shipmentRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.stockRepository = stockRepository;
        this.userAccountRepository = userAccountRepository;
        this.orderService = orderService;
    }

    // ---------- pregled ----------

    // najnovije prve; status nije poslat = sve
    @Transactional(readOnly = true)
    public Page<ModeratorOrderItem> list(OrderStatus status, Pageable pageable)
    {
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<CustomerOrder> page = status == null ? orderRepository.findAll(newestFirst) : orderRepository.findByStatus(status, newestFirst);

        List<Long> ids = page.getContent().stream().map(CustomerOrder::getId).toList();
        Map<Long, List<Payment>> payments = successfulPayments(ids);

        return page.map(o -> {
            PaymentMethod method = paymentMethod(o, payments.getOrDefault(o.getId(), List.of()));
            boolean paid = payments.containsKey(o.getId());
            return new ModeratorOrderItem(o.getId(), o.getNumber(), o.getStatus(), o.getCreatedAt(), o.getRecipientName(), o.getTotal(), method, paid);
        });
    }

    @Transactional(readOnly = true)
    public ModeratorOrderResponse detail(Long id)
    {
        CustomerOrder order = orderRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Porudžbina ne postoji!"));
        return toResponse(order);
    }

    // ---------- otprema i isporuka ----------

    // kurir + broj za pracenje; roba se skida sa zalihe i rezervacije; PROCESSING -> SHIPPED
    public ModeratorOrderResponse ship(CurrentUser moderator, Long id, ShipmentRequest body)
    {
        CustomerOrder order = lockOrder(id);
        if (order.getStatus() != OrderStatus.PROCESSING)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Može da se pošalje samo porudžbina u obradi (sada: " + order.getStatus() + ")!");
        }

        order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getProductId))
                .forEach(item -> {
                    if (stockRepository.ship(item.getProductId(), item.getQuantity()) == 0)
                    {
                        throw new ApiException(HttpStatus.CONFLICT, "Zaliha za „" + item.getName() + "“ nije usklađena sa rezervacijom! Proverite zalihe.");
                    }
                });

        String courier = body.courier().strip();
        String tracking = body.trackingNumber().strip();
        shipmentRepository.save(new Shipment(order, courier, tracking));
        order.changeStatus(OrderStatus.SHIPPED, account(moderator), "Poslato: " + courier + ", " + tracking);
        return toResponse(order);
    }

    // SHIPPED -> DELIVERED; od ovog trenutka tece rok od 14 dana za povracaj
    public ModeratorOrderResponse deliver(CurrentUser moderator, Long id)
    {
        CustomerOrder order = lockOrder(id);
        order.changeStatus(OrderStatus.DELIVERED, account(moderator), "Isporučeno");
        shipmentRepository.findByOrderId(order.getId()).ifPresent(Shipment::markDelivered);
        return toResponse(order);
    }

    // kurir je naplatio pouzece; upisuje se uplata u iznosu porudzbine
    public ModeratorOrderResponse cashPayment(CurrentUser moderator, Long id)
    {
        CustomerOrder order = lockOrder(id);
        if (order.getStatus() != OrderStatus.SHIPPED && order.getStatus() != OrderStatus.DELIVERED)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Uplata pouzećem se upisuje tek kad je paket poslat ili isporučen!");
        }
        List<Payment> paid = paymentRepository.findByOrderIdInAndSuccessfulTrue(List.of(order.getId()));
        if (!paid.isEmpty())
        {
            throw new ApiException(HttpStatus.CONFLICT, paid.getFirst().getMethod() == PaymentMethod.CARD
                    ? "Porudžbina je plaćena karticom!"
                    : "Uplata je već upisana!");
        }
        paymentRepository.save(new Payment(order, PaymentMethod.CASH_ON_DELIVERY, order.getTotal(), true, null));
        return toResponse(order);
    }

    // ---------- pomocno ----------

    private CustomerOrder lockOrder(Long id)
    {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Porudžbina ne postoji!"));
    }

    private UserAccount account(CurrentUser user)
    {
        return user == null ? null : userAccountRepository.getReferenceById(user.getId());
    }

    private Map<Long, List<Payment>> successfulPayments(Collection<Long> orderIds)
    {
        if (orderIds.isEmpty())
        {
            return Map.of();
        }
        return paymentRepository.findByOrderIdInAndSuccessfulTrue(orderIds).stream()
                .collect(Collectors.groupingBy(p -> p.getOrder().getId()));
    }

    // Kako je placeno: uspesno placanje odredjuje nacin; bez njega, porudzbina posle CREATED je pouzece (kartica bez uspeha ne prolazi dalje).
    static PaymentMethod paymentMethod(CustomerOrder order, List<Payment> successful)
    {
        if (!successful.isEmpty())
        {
            return successful.getFirst().getMethod();
        }
        return AFTER_PAYMENT.contains(order.getStatus()) ? PaymentMethod.CASH_ON_DELIVERY : null;
    }

    private ModeratorOrderResponse toResponse(CustomerOrder order)
    {
        List<Payment> successful = paymentRepository.findByOrderIdInAndSuccessfulTrue(List.of(order.getId()));
        BigDecimal refunded = successful.stream()
                .map(p -> refundRepository.sumByPaymentId(p.getId()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ModeratorOrderResponse(orderService.toDetail(order), paymentMethod(order, successful), !successful.isEmpty(), refunded);
    }
}
