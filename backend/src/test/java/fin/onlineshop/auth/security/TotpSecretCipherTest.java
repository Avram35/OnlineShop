package fin.onlineshop.auth.security;

import org.junit.jupiter.api.Test;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TotpSecretCipherTest {

    private static final byte[] SECRET = Totp.newSecret();

    private static TotpSecretCipher cipher(int fill)
    {
        byte[] key = new byte[32];
        Arrays.fill(key, (byte) fill);
        return new TotpSecretCipher(Base64.getEncoder().encodeToString(key));
    }

    @Test
    void secretIsEncryptedAndReadBack() throws Exception
    {
        String stored = cipher(1).encrypt(SECRET, 5L);
        assertThat(stored).isNotEqualTo(cipher(1).encrypt(SECRET, 5L)).hasSizeLessThan(255);
        assertThat(cipher(1).decrypt(stored, 5L)).isEqualTo(SECRET);
    }

    @Test
    void otherKeyOrOtherAccountCannotReadIt()
    {
        String stored = cipher(1).encrypt(SECRET, 5L);
        assertThatThrownBy(() -> cipher(2).decrypt(stored, 5L)).isInstanceOf(GeneralSecurityException.class);
        assertThatThrownBy(() -> cipher(1).decrypt(stored, 6L)).isInstanceOf(GeneralSecurityException.class);
    }

    @Test
    void keyIsOptionalButMustBeValid()
    {
        assertThat(new TotpSecretCipher("").isConfigured()).isFalse();
        assertThat(cipher(1).isConfigured()).isTrue();
        assertThatThrownBy(() -> new TotpSecretCipher("prekratko")).hasMessageContaining("TOTP_KEY");
    }
}
