package fin.onlineshop.auth.security;

import org.springframework.web.util.UriUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;

public final class Totp {

    public static final int STEP_SECONDS = 30;
    private static final int SECRET_BYTES = 20;
    private static final int WINDOW = 1;
    private static final String ISSUER = "OnlineShop";
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Totp()
    {
    }

    public static byte[] newSecret()
    {
        byte[] secret = new byte[SECRET_BYTES];
        RANDOM.nextBytes(secret);
        return secret;
    }

    public static long stepAt(Instant time)
    {
        return Math.floorDiv(time.getEpochSecond(), (long) STEP_SECONDS);
    }

    public static String code(byte[] secret, long step)
    {
        try
        {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int number = ByteBuffer.wrap(hash, offset, Integer.BYTES).getInt() & 0x7fffffff;
            return String.format("%06d", number % 1_000_000);
        }
        catch (GeneralSecurityException e)
        {
            throw new IllegalStateException(e);
        }
    }

    public static OptionalLong matchingStep(byte[] secret, String code, Instant now, Long lastUsedStep)
    {
        long current = stepAt(now);
        for (long step = current - WINDOW; step <= current + WINDOW; step++)
        {
            boolean unused = lastUsedStep == null || step > lastUsedStep;
            if (unused && code(secret, step).equals(code))
            {
                return OptionalLong.of(step);
            }
        }
        return OptionalLong.empty();
    }

    public static String base32(byte[] bytes)
    {
        StringBuilder text = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte b : bytes)
        {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5)
            {
                bits -= 5;
                text.append(BASE32.charAt((buffer >> bits) & 31));
            }
        }
        if (bits > 0)
        {
            text.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        }
        return text.toString();
    }

    public static String otpauthUri(String email, byte[] secret)
    {
        return "otpauth://totp/" + ISSUER + ":" + UriUtils.encode(email, StandardCharsets.UTF_8)
                + "?secret=" + base32(secret) + "&issuer=" + ISSUER + "&algorithm=SHA1&digits=6&period=" + STEP_SECONDS;
    }
}
