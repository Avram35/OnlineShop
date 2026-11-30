package fin.onlineshop.cart.service;

import fin.onlineshop.cart.repository.CartRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// Svake noci u 3:30 brise korpe gostiju koje niko nije dirao 30 dana (koliko vazi i kolacic).
// Inace bi svaki posetilac koji nesto stavi u korpu i ode zauvek ostavio red u bazi.
@Component
public class CartCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(CartCleanupJob.class);

    private final CartRepository cartRepository;

    public CartCleanupJob(CartRepository cartRepository)
    {
        this.cartRepository = cartRepository;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void deleteOldGuestCarts()
    {
        int deleted = cartRepository.deleteGuestCartsUpdatedBefore(LocalDateTime.now().minus(GuestCartCookie.MAX_AGE));
        if (deleted > 0)
        {
            log.info("Obrisano starih korpi gostiju: {}", deleted);
        }
    }
}
