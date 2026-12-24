package fin.onlineshop.auth.security;

import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.common.Hashing;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

@Component
public class KnownDeviceCookie {

    static final String PREFIX = "KNOWN_DEVICE_";
    private static final String PATH = "/api/auth";
    private static final Duration VALID_FOR = Duration.ofDays(90);

    private final boolean secure;

    public KnownDeviceCookie(@Value("${server.servlet.session.cookie.secure:true}") boolean secure)
    {
        this.secure = secure;
    }

    public Optional<String> deviceId(HttpServletRequest request, UserAccount account)
    {
        if (request.getCookies() == null)
        {
            return Optional.empty();
        }
        for (Cookie cookie : request.getCookies())
        {
            if (cookie.getName().equals(PREFIX + account.getId()))
            {
                return verify(cookie.getValue(), account);
            }
        }
        return Optional.empty();
    }

    public void remember(HttpServletRequest request, HttpServletResponse response, UserAccount account)
    {
        String device = deviceId(request, account).orElseGet(Hashing::newToken);
        String expires = String.valueOf(Instant.now().plus(VALID_FOR).getEpochSecond());
        set(response, account.getId(), device + "." + expires + "." + sign(device, expires, account), VALID_FOR);
    }

    public void forget(HttpServletResponse response, Long accountId)
    {
        set(response, accountId, "", Duration.ZERO);
    }

    private void set(HttpServletResponse response, Long accountId, String value, Duration maxAge)
    {
        ResponseCookie cookie = ResponseCookie.from(PREFIX + accountId, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(PATH)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private static Optional<String> verify(String value, UserAccount account)
    {
        String[] parts = value.split("\\.", -1);
        if (parts.length != 3 || !Hashing.isToken(parts[0]) || !parts[1].matches("[0-9]{1,12}"))
        {
            return Optional.empty();
        }
        byte[] expected = sign(parts[0], parts[1], account).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, parts[2].getBytes(StandardCharsets.UTF_8))
                || Long.parseLong(parts[1]) <= Instant.now().getEpochSecond())
        {
            return Optional.empty();
        }
        return Optional.of(parts[0]);
    }

    private static String sign(String device, String expires, UserAccount account)
    {
        try
        {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(account.getPasswordHash().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signature = mac.doFinal(("known-device|" + account.getId() + "|" + device + "|" + expires).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(signature);
        }
        catch (GeneralSecurityException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
