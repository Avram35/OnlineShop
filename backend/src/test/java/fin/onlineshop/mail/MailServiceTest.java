package fin.onlineshop.mail;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@ExtendWith(OutputCaptureExtension.class)
class MailServiceTest {

    private static final Email EMAIL = new Email("kupac.mail@example.com", "Naslov", "Tajni tekst");

    @EnableTransactionManagement
    static class TransactionConfig { }

    private static class NoDatabase extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() { return new Object(); }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) { }

        @Override
        protected void doCommit(DefaultTransactionStatus status) { }

        @Override
        protected void doRollback(DefaultTransactionStatus status) { }
    }

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final MailService service = new MailService(sender, "smtp.example.com", "Prodavnica <shop@example.com>");
    private final TransactionTemplate transaction = new TransactionTemplate(new NoDatabase());
    private AnnotationConfigApplicationContext context;

    @BeforeEach
    void start()
    {
        context = new AnnotationConfigApplicationContext();
        context.register(TransactionConfig.class);
        context.registerBean(MailService.class, () -> service);
        context.refresh();
    }

    @AfterEach
    void stop()
    {
        context.close();
    }

    @Test
    void sendsAfterCommit()
    {
        transaction.executeWithoutResult(status -> {
            context.publishEvent(EMAIL);
            verify(sender, never()).send(any(SimpleMailMessage.class));
        });

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender, timeout(5000)).send(sent.capture());
        assertThat(sent.getValue().getFrom()).isEqualTo("Prodavnica <shop@example.com>");
        assertThat(sent.getValue().getTo()).containsExactly("kupac.mail@example.com");
        assertThat(sent.getValue().getSubject()).isEqualTo("Naslov");
        assertThat(sent.getValue().getText()).isEqualTo("Tajni tekst");
    }

    @Test
    void rollbackSendsNothing()
    {
        transaction.executeWithoutResult(status -> {
            context.publishEvent(EMAIL);
            status.setRollbackOnly();
        });

        context.close();
        verify(sender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void failureIsLoggedWithoutPersonalData(CapturedOutput output)
    {
        doThrow(new MailSendException("550 kupac.mail@example.com")).when(sender).send(any(SimpleMailMessage.class));

        service.send(EMAIL);
        context.close();

        assertThat(output.getOut()).contains("Email \"Naslov\" nije poslat: MailSendException");
        assertThat(output.getOut()).doesNotContain("kupac.mail@example.com").doesNotContain("Tajni tekst");
        assertThat(EMAIL.toString()).isEqualTo("Email[Naslov]");
    }

    @ParameterizedTest
    @CsvSource({"'', shop@example.com", "smtp.example.com, ''"})
    void withoutSettingsNothingIsSent(String host, String from) throws Exception
    {
        MailService off = new MailService(sender, host, from);
        off.send(EMAIL);
        off.close();
        verify(sender, never()).send(any(SimpleMailMessage.class));
    }
}
