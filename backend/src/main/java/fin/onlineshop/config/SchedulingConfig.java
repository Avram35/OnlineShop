package fin.onlineshop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Ukljucuje @Scheduled poslove: brisanje starih korpi gostiju, kasnije istek rezervacije porudzbine (30 min).
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
