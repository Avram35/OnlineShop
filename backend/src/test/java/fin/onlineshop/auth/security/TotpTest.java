package fin.onlineshop.auth.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TotpTest {

    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    private static final Instant NOW = Instant.ofEpochSecond(1_234_567_890);

    @ParameterizedTest
    @CsvSource({"59,287082", "1111111109,081804", "1111111111,050471", "1234567890,005924", "2000000000,279037", "20000000000,353130"})
    void codesMatchRfc6238(long time, String expected)
    {
        assertThat(Totp.code(SECRET, Totp.stepAt(Instant.ofEpochSecond(time)))).isEqualTo(expected);
    }

    @Test
    void acceptsOnlyNeighbouringSteps()
    {
        long step = Totp.stepAt(NOW);
        for (long offset = -1; offset <= 1; offset++)
        {
            assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step + offset), NOW, null)).hasValue(step + offset);
        }
        assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step - 2), NOW, null)).isEmpty();
        assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step + 2), NOW, null)).isEmpty();
    }

    @Test
    void usedCodeIsRejected()
    {
        long step = Totp.stepAt(NOW);
        assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step), NOW, step)).isEmpty();
        assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step - 1), NOW, step)).isEmpty();
        assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step + 1), NOW, step)).hasValue(step + 1);
    }

    @Test
    void uriContainsEverythingForAuthenticatorApp()
    {
        assertThat(Totp.otpauthUri("ana+1@test.rs", SECRET)).isEqualTo(
                "otpauth://totp/OnlineShop:ana%2B1%40test.rs?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=OnlineShop&algorithm=SHA1&digits=6&period=30");
        assertThat(Totp.newSecret()).hasSize(20).isNotEqualTo(Totp.newSecret());
    }
}
