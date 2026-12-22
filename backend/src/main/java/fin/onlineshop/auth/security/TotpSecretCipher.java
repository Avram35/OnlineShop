package fin.onlineshop.auth.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class TotpSecretCipher {

    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec key;

    public TotpSecretCipher(@Value("${shop.two-factor.key:}") String key)
    {
        this.key = key.isBlank() ? null : new SecretKeySpec(decodeKey(key.strip()), "AES");
    }

    public boolean isConfigured()
    {
        return key != null;
    }

    public String encrypt(byte[] secret, Long accountId)
    {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        try
        {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, iv, accountId).doFinal(secret);
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
        }
        catch (GeneralSecurityException e)
        {
            throw new IllegalStateException(e);
        }
    }

    public byte[] decrypt(String stored, Long accountId) throws GeneralSecurityException
    {
        byte[] bytes = Base64.getDecoder().decode(stored);
        byte[] iv = new byte[IV_BYTES];
        ByteBuffer.wrap(bytes).get(iv);
        return cipher(Cipher.DECRYPT_MODE, iv, accountId).doFinal(bytes, IV_BYTES, bytes.length - IV_BYTES);
    }

    private Cipher cipher(int mode, byte[] iv, Long accountId) throws GeneralSecurityException
    {
        if (key == null)
        {
            throw new GeneralSecurityException("TOTP_KEY nije postavljen");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(("totp|" + accountId).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    private static byte[] decodeKey(String text)
    {
        byte[] bytes;
        try
        {
            bytes = Base64.getDecoder().decode(text);
        }
        catch (IllegalArgumentException e)
        {
            bytes = new byte[0];
        }
        if (bytes.length != KEY_BYTES)
        {
            throw new IllegalStateException("TOTP_KEY mora biti 32 bajta u base64 obliku (openssl rand -base64 32)");
        }
        return bytes;
    }
}
