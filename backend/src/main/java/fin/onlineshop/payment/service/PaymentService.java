package fin.onlineshop.payment.service;

import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.ApiException;
import fin.onlineshop.order.dto.OrderDetailResponse;
import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderStatus;
import fin.onlineshop.order.repository.CustomerOrderRepository;
import fin.onlineshop.order.service.OrderService;
import fin.onlineshop.payment.client.PaymentProviderClient;
import fin.onlineshop.payment.client.ProviderResult;
import fin.onlineshop.payment.dto.PaymentRequest;
import fin.onlineshop.payment.entity.Payment;
import fin.onlineshop.payment.entity.PaymentMethod;
import fin.onlineshop.payment.repository.PaymentRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

// Placanje karticom preko simuliranog provajdera ili pouzecem.
// Porudzbina je zakljucana (FOR UPDATE) od provere do upisa, pa dupli klik ili istovremeni istek rezervacije
// ne mogu da je plate dvaput ili da je otkazu usred placanja.
@Service
@Transactional
public class PaymentService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    private static final String NOT_FOUND = "Porudžbina ne postoji!";

    private final CustomerOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrderService orderService;
    private final PaymentProviderClient provider;

    public PaymentService(CustomerOrderRepository orderRepository, PaymentRepository paymentRepository, UserAccountRepository userAccountRepository, OrderService orderService, PaymentProviderClient provider)
    {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.userAccountRepository = userAccountRepository;
        this.orderService = orderService;
        this.provider = provider;
    }

    // Ishod za kontroler: 200 sa porudzbinom, ili 402/503 sa porukom.
    // Neuspeh se NE baca kao izuzetak, jer bi rollback obrisao i zapis o neuspelom pokusaju.
    public record Result(HttpStatus status, String message, OrderDetailResponse order) { }

    public Result pay(CurrentUser user, Long orderId, PaymentRequest body, HttpServletRequest request)
    {
        // ista provera vlasnistva kao za pregled porudzbine: tudja = 404 (IDOR)
        CustomerOrder order = orderRepository.findByIdForUpdate(orderId)
                .filter(o -> orderService.canAccess(o, user, request))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));

        if (order.getStatus() != OrderStatus.CREATED)
        {
            throw new ApiException(HttpStatus.CONFLICT, order.getStatus() == OrderStatus.CANCELLED
                    ? "Porudžbina je otkazana i ne može da se plati!"
                    : "Porudžbina je već plaćena!");
        }
        if (order.getReservationExpiresAt().isBefore(LocalDateTime.now()))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Rok za plaćanje je istekao! Roba više nije rezervisana.");
        }

        UserAccount changedBy = user == null ? null : userAccountRepository.getReferenceById(user.getId());

        // pouzece -> odmah u obradu; uplatu upisuje moderator kad kurir naplati
        if (body.method() == PaymentMethod.CASH_ON_DELIVERY)
        {
            order.changeStatus(OrderStatus.PROCESSING, changedBy, "Plaćanje pouzećem");
            return new Result(HttpStatus.OK, null, orderService.toDetail(order));
        }

        if (body.card() == null)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("card", "Unesite podatke o kartici!"));
        }

        if (paymentRepository.countByOrderIdAndSuccessfulFalse(order.getId()) >= MAX_FAILED_ATTEMPTS)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Previše neuspešnih pokušaja plaćanja! Izaberite pouzeće ili napravite novu porudžbinu.");
        }

        // iznos uvek iz porudzbine, nikad iz zahteva
        ProviderResult result = provider.charge(order.getNumber(), order.getTotal(), body.card());

        switch (result.outcome())
        {
            case UNAVAILABLE ->
            {
                paymentRepository.save(new Payment(order, PaymentMethod.CARD, order.getTotal(), false, null));
                return new Result(HttpStatus.SERVICE_UNAVAILABLE, "Plaćanje trenutno nije moguće. Pokušajte ponovo za par minuta!", null);
            }
            case DECLINED ->
            {
                checkNotProcessed(result.transactionId());
                paymentRepository.save(new Payment(order, PaymentMethod.CARD, order.getTotal(), false, result.transactionId()));
                String reason = result.reason() == null || result.reason().isBlank() ? "kartica je odbijena" : result.reason();
                // porudzbina ostaje CREATED, moze ponovo dok rezervacija vazi
                return new Result(HttpStatus.PAYMENT_REQUIRED, "Plaćanje je odbijeno: " + reason + ". Pokušajte ponovo ili izaberite pouzeće.", null);
            }
            default ->
            {
                checkNotProcessed(result.transactionId());
                paymentRepository.save(new Payment(order, PaymentMethod.CARD, order.getTotal(), true, result.transactionId()));
                order.changeStatus(OrderStatus.PROCESSING, changedBy, "Plaćeno karticom");
                return new Result(HttpStatus.OK, null, orderService.toDetail(order));
            }
        }
    }

    // ista oznaka transakcije drugi put ne menja nista (i UNIQUE u bazi kao poslednja odbrana)
    private void checkNotProcessed(String transactionId)
    {
        if (paymentRepository.existsByTransactionId(transactionId))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Ova transakcija je već obrađena!");
        }
    }
}
