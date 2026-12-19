package fin.onlineshop.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Svakog minuta otkazuje neplacene porudzbine kojima je istekla rezervacija i vraca robu u dostupnu. 
// Posle placanja (sledeca grana) porudzbina vise nije CREATED, pa je ovaj posao ne dira.
@Component
public class ReservationExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryJob.class);

    private final OrderService orderService;

    public ReservationExpiryJob(OrderService orderService)
    {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void cancelExpiredReservations()
    {
        int cancelled = orderService.cancelExpiredReservations();
        if (cancelled > 0)
        {
            log.info("Otkazano porudzbina sa isteklom rezervacijom: {}", cancelled);
        }
    }
}
