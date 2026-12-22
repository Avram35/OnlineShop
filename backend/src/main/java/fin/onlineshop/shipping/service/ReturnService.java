package fin.onlineshop.shipping.service;

import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.catalog.repository.StockRepository;
import fin.onlineshop.common.ApiException;
import fin.onlineshop.order.dto.OrderDetailResponse;
import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderItem;
import fin.onlineshop.order.entity.OrderStatus;
import fin.onlineshop.order.repository.CustomerOrderRepository;
import fin.onlineshop.order.service.OrderMailer;
import fin.onlineshop.order.service.OrderService;
import fin.onlineshop.payment.entity.Payment;
import fin.onlineshop.payment.entity.Refund;
import fin.onlineshop.payment.repository.PaymentRepository;
import fin.onlineshop.payment.repository.RefundRepository;
import fin.onlineshop.shipping.dto.ReturnResponse;
import fin.onlineshop.shipping.entity.ReturnRequest;
import fin.onlineshop.shipping.entity.ReturnStatus;
import fin.onlineshop.shipping.entity.Shipment;
import fin.onlineshop.shipping.repository.ReturnRequestRepository;
import fin.onlineshop.shipping.repository.ShipmentRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;

@Service
@Transactional
public class ReturnService {

    private final ReturnRequestRepository returnRepository;
    private final CustomerOrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final StockRepository stockRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrderService orderService;
    private final OrderMailer mailer;
    private final int returnDays;

    public ReturnService(ReturnRequestRepository returnRepository, CustomerOrderRepository orderRepository, ShipmentRepository shipmentRepository, PaymentRepository paymentRepository,
                         RefundRepository refundRepository, StockRepository stockRepository, UserAccountRepository userAccountRepository, OrderService orderService, OrderMailer mailer,
                         @Value("${shop.return-days}") int returnDays)
    {
        this.returnRepository = returnRepository;
        this.orderRepository = orderRepository;
        this.shipmentRepository = shipmentRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.stockRepository = stockRepository;
        this.userAccountRepository = userAccountRepository;
        this.orderService = orderService;
        this.mailer = mailer;
        this.returnDays = returnDays;
    }

    public OrderDetailResponse request(CurrentUser user, Long orderId, String reason, HttpServletRequest httpRequest)
    {
        CustomerOrder order = orderRepository.findByIdForUpdate(orderId)
                .filter(o -> orderService.canAccess(o, user, httpRequest))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Porudžbina ne postoji!"));

        if (order.getStatus() != OrderStatus.DELIVERED)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Povraćaj može da se zatraži samo za isporučenu porudžbinu!");
        }
        if (returnRepository.existsByOrderId(order.getId()))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Zahtev za povraćaj za ovu porudžbinu već postoji!");
        }
        LocalDateTime deliveredAt = shipmentRepository.findByOrderId(order.getId()).map(Shipment::getDeliveredAt).orElse(null);
        if (deliveredAt == null || deliveredAt.plusDays(returnDays).isBefore(LocalDateTime.now()))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Rok za povraćaj (" + returnDays + " dana od isporuke) je istekao!");
        }

        returnRepository.save(new ReturnRequest(order, reason.strip()));
        return orderService.toDetail(order);
    }

    @Transactional(readOnly = true)
    public Page<ReturnResponse> list(ReturnStatus status, Pageable pageable)
    {
        Pageable oldestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "requestedAt", "id"));
        Page<ReturnRequest> page = status == null ? returnRepository.findAll(oldestFirst) : returnRepository.findByStatus(status, oldestFirst);
        return page.map(r -> toResponse(r, refundedFor(r.getOrder())));
    }

    public ReturnResponse approve(CurrentUser moderator, Long returnId)
    {
        ReturnRequest returnRequest = lock(returnId, ReturnStatus.REQUESTED);
        returnRequest.decide(ReturnStatus.APPROVED, account(moderator));
        mailer.returnApproved(returnRequest.getOrder());
        return toResponse(returnRequest, BigDecimal.ZERO);
    }

    public ReturnResponse received(CurrentUser moderator, Long returnId)
    {
        ReturnRequest returnRequest = returnRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zahtev za povraćaj ne postoji!"));
        if (returnRequest.getStatus() != ReturnStatus.APPROVED)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Roba može da se primi samo za odobren povraćaj!");
        }
        CustomerOrder order = orderRepository.findByIdForUpdate(returnRequest.getOrder().getId()).orElseThrow();
        UserAccount account = account(moderator);

        order.changeStatus(OrderStatus.RETURNED, account, "Roba iz povraćaja primljena");

        order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getProductId))
                .forEach(item -> stockRepository.restock(item.getProductId(), item.getQuantity()));

        for (Payment payment : paymentRepository.findSuccessfulForUpdate(order.getId()))
        {
            BigDecimal remaining = payment.getAmount().subtract(refundRepository.sumByPaymentId(payment.getId()));
            if (remaining.signum() > 0)
            {
                refundRepository.save(new Refund(payment, remaining));
            }
        }

        returnRequest.markReceived();
        BigDecimal refunded = refundedFor(order);
        mailer.returned(order, refunded);
        return toResponse(returnRequest, refunded);
    }

    public ReturnResponse reject(CurrentUser moderator, Long returnId)
    {
        ReturnRequest returnRequest = lock(returnId, ReturnStatus.REQUESTED, ReturnStatus.APPROVED);
        returnRequest.decide(ReturnStatus.REJECTED, account(moderator));
        mailer.returnRejected(returnRequest.getOrder());
        return toResponse(returnRequest, BigDecimal.ZERO);
    }

    private ReturnRequest lock(Long returnId, ReturnStatus... allowed)
    {
        ReturnRequest returnRequest = returnRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zahtev za povraćaj ne postoji!"));
        if (!java.util.List.of(allowed).contains(returnRequest.getStatus()))
        {
            throw new ApiException(HttpStatus.CONFLICT, "O ovom zahtevu je već odlučeno!");
        }
        return returnRequest;
    }

    private UserAccount account(CurrentUser user)
    {
        return user == null ? null : userAccountRepository.getReferenceById(user.getId());
    }

    private BigDecimal refundedFor(CustomerOrder order)
    {
        return paymentRepository.findByOrderIdInAndSuccessfulTrue(java.util.List.of(order.getId())).stream()
                .map(p -> refundRepository.sumByPaymentId(p.getId()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static ReturnResponse toResponse(ReturnRequest r, BigDecimal refunded)
    {
        return new ReturnResponse(r.getId(), r.getOrder().getId(), r.getOrder().getNumber(), r.getReason(), r.getStatus(), r.getRequestedAt(), r.getProcessedAt(), r.getReceivedAt(), refunded);
    }
}
