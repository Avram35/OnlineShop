package fin.onlineshop.auth.security;

import fin.onlineshop.common.Hashing;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class BackupCodes {

    private static final int COUNT = 10;
    private static final int LENGTH = 12;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private BackupCodes()
    {
    }

    public static List<String> generate()
    {
        return Stream.generate(BackupCodes::newCode).distinct().limit(COUNT).toList();
    }

    public static String normalize(String code)
    {
        return code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    public static String hash(String code)
    {
        return Hashing.sha256(normalize(code));
    }

    private static String newCode()
    {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LENGTH; i++)
        {
            if (i > 0 && i % 4 == 0)
            {
                code.append('-');
            }
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
