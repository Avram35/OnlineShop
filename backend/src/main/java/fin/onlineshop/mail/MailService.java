package fin.onlineshop.mail;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final int THREADS = 2;
    private static final int MAX_WAITING = 500;

    private final JavaMailSender sender;
    private final String from;
    private final boolean enabled;
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(THREADS, THREADS, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(MAX_WAITING));

    public MailService(JavaMailSender sender, @Value("${spring.mail.host:}") String host, @Value("${shop.mail.from:}") String from)
    {
        this.sender = sender;
        this.from = from;
        this.enabled = !host.isBlank() && !from.isBlank();
        if (!enabled)
        {
            log.warn("Slanje emaila je iskljuceno: MAIL_HOST ili MAIL_FROM nije podesen");
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void send(Email email)
    {
        if (!enabled)
        {
            return;
        }
        try
        {
            executor.execute(() -> deliver(email));
        }
        catch (RejectedExecutionException e)
        {
            log.error("Email \"{}\" nije poslat: previse emailova ceka", email.subject());
        }
    }

    private void deliver(Email email)
    {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email.to());
        message.setSubject(email.subject());
        message.setText(email.text());
        try
        {
            sender.send(message);
        }
        catch (MailException e)
        {
            log.error("Email \"{}\" nije poslat: {}", email.subject(), e.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void close() throws InterruptedException
    {
        executor.shutdown();
        if (!executor.awaitTermination(15, TimeUnit.SECONDS))
        {
            log.error("Neposlatih emailova pri gasenju: {}", executor.shutdownNow().size());
        }
    }
}
