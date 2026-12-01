package fin.onlineshop.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

// Nasumicni tokeni i SHA-256. U bazi se cuva samo hash tokena, pa ko procita bazu ne moze da ga iskoristi.
public final class Hashing {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern TOKEN_FORMAT = Pattern.compile("^[A-Za-z0-9_-]{43}$"); // 32 bajta u base64url

    private Hashing()
    {
    }

    // 256 nasumicnih bita, bezbedno za URL
    public static String newToken()
    {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // da li je token u obliku koji pravi newToken (drugi se ni ne traze u bazi)
    public static boolean isToken(String value)
    {
        return value != null && TOKEN_FORMAT.matcher(value).matches();
    }

    public static String sha256(String value)
    {
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException(e); // SHA-256 postoji u svakoj Javi
        }
    }
}
