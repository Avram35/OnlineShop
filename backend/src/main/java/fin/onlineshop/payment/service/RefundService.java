package fin.onlineshop.payment.service;

import fin.onlineshop.payment.entity.Payment;
import fin.onlineshop.payment.entity.Refund;
import fin.onlineshop.payment.repository.PaymentRepository;
import fin.onlineshop.payment.repository.RefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class RefundService {

    private final PaymentRepository payments;
    private final RefundRepository refunds;

    public RefundService(PaymentRepository payments, RefundRepository refunds)
    {
        this.payments = payments;
        this.refunds = refunds;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public BigDecimal refundRemaining(Long orderId)
    {
        BigDecimal total = BigDecimal.ZERO;
        for (Payment payment : payments.findSuccessfulForUpdate(orderId))
        {
            BigDecimal remaining = payment.getAmount().subtract(refunds.sumByPaymentId(payment.getId()));
            if (remaining.signum() > 0)
            {
                refunds.save(new Refund(payment, remaining));
                total = total.add(remaining);
            }
        }
        return total;
    }
}
