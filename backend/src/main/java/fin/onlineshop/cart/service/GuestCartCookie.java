package fin.onlineshop.cart.service;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

// Kolacic CART_TOKEN za korpu gosta (POR-01): nasumican token od 256 bita, HttpOnly (JS ga ne vidi),
// SameSite=Lax, Secure kao i kolacic sesije. Vazi 30 dana, pa korpa ostaje i kad se zatvori pregledac.
// U bazi se cuva samo SHA-256 tokena.
@Component
public class GuestCartCookie {

    static final String NAME = "CART_TOKEN";
    static final Duration MAX_AGE = Duration.ofDays(30);
    private static final String PATH = "/api/cart";
    private static final Pattern FORMAT = Pattern.compile("^[A-Za-z0-9_-]{43}$"); // 32 bajta u base64url

    private static final SecureRandom RANDOM = new SecureRandom();

    private final boolean secure;

    public GuestCartCookie(@Value("${server.servlet.session.cookie.secure:true}") boolean secure)
    {
        this.secure = secure;
    }

    // token iz zahteva; null ako ga nema ili nije u nasem obliku (tada se ni ne trazi u bazi)
    public String read(HttpServletRequest request)
    {
        if (request.getCookies() == null)
        {
            return null;
        }
        for (Cookie cookie : request.getCookies())
        {
            if (NAME.equals(cookie.getName()) && cookie.getValue() != null && FORMAT.matcher(cookie.getValue()).matches())
            {
                return cookie.getValue();
            }
        }
        return null;
    }

    // novi token uvek pravi server; token koji klijent sam izmisli se nikad ne prihvata
    public String issue(HttpServletResponse response)
    {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        write(response, token, MAX_AGE);
        return token;
    }

    public void clear(HttpServletResponse response)
    {
        write(response, "", Duration.ZERO);
    }

    public static String hash(String token)
    {
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException(e); // SHA-256 postoji u svakoj Javi
        }
    }

    private void write(HttpServletResponse response, String value, Duration maxAge)
    {
        ResponseCookie cookie = ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(PATH)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
