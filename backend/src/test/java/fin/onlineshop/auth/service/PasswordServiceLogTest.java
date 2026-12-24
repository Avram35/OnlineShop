package fin.onlineshop.auth.service;

import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.PasswordResetTokenRepository;
import fin.onlineshop.auth.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class PasswordServiceLogTest {

    private static final String EMAIL = "kupac.log@example.com";

    private static final String TOKEN = "[A-Za-z0-9_-]{43}";

    private static UserAccountRepository usersWithAccount()
    {
        UserAccount account = mock(UserAccount.class);
        when(account.getId()).thenReturn(4242L);
        when(account.getEmail()).thenReturn(EMAIL);
        when(account.isActive()).thenReturn(true);

        UserAccountRepository users = mock(UserAccountRepository.class);
        when(users.findByEmail(anyString())).thenReturn(Optional.of(account));
        return users;
    }

    private PasswordService service(boolean logLink)
    {
        return new PasswordService(usersWithAccount(), mock(PasswordResetTokenRepository.class), mock(PasswordEncoder.class), mock(AuditService.class),
                new LoginThrottle(), mock(ApplicationEventPublisher.class), "https://shop.example.com", 60, logLink);
    }

    @Test
    void withoutDevSwitchLogHasNoLinkAndNoEmail(CapturedOutput output)
    {
        service(false).requestReset(EMAIL);

        assertThat(output.getOut()).contains("Zatrazena nova lozinka za nalog 4242");
        assertThat(output.getOut()).doesNotContain(EMAIL).doesNotContain("reset-lozinke").doesNotContain("token=");
        assertThat(output.getOut()).doesNotContainPattern(TOKEN);
    }

    @Test
    void devSwitchLogsWholeLink(CapturedOutput output)
    {
        service(true).requestReset(EMAIL);

        assertThat(output.getOut()).contains("Link za novu lozinku (" + EMAIL + "): https://shop.example.com/reset-lozinke?token=");
    }

    @ParameterizedTest
    @CsvSource({"dev,true", "prod,false", "default,false"})
    void onlyDevProfileLogsLink(String profile, boolean linkInLog, CapturedOutput output)
    {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=" + profile)
                .withBean(UserAccountRepository.class, PasswordServiceLogTest::usersWithAccount)
                .withBean(PasswordResetTokenRepository.class, () -> mock(PasswordResetTokenRepository.class))
                .withBean(PasswordEncoder.class, () -> mock(PasswordEncoder.class))
                .withBean(AuditService.class, () -> mock(AuditService.class))
                .withBean(LoginThrottle.class)
                .withBean(PasswordService.class)
                .run(context -> context.getBean(PasswordService.class).requestReset(EMAIL));

        assertThat(output.getOut().contains("/reset-lozinke?token=")).isEqualTo(linkInLog);
        assertThat(output.getOut().contains(EMAIL)).isEqualTo(linkInLog);
        assertThat(output.getOut().contains("Zatrazena nova lozinka za nalog 4242")).isEqualTo(!linkInLog);
    }
}
