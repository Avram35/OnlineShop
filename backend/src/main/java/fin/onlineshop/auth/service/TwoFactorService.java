package fin.onlineshop.auth.service;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.auth.dto.TwoFactorSetupResponse;
import fin.onlineshop.auth.dto.TwoFactorStatusResponse;
import fin.onlineshop.auth.entity.BackupCode;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.BackupCodeRepository;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.auth.security.BackupCodes;
import fin.onlineshop.auth.security.Totp;
import fin.onlineshop.auth.security.TotpSecretCipher;
import fin.onlineshop.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.GeneralSecurityException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

@Service
@Transactional
public class TwoFactorService {

    private static final Logger log = LoggerFactory.getLogger(TwoFactorService.class);
    private static final String WRONG_CODE = "Kod nije tačan ili je već iskorišćen!";

    private final UserAccountRepository users;
    private final BackupCodeRepository backupCodes;
    private final PasswordEncoder passwordEncoder;
    private final TotpSecretCipher cipher;
    private final AuditService audit;
    private final boolean required;

    public TwoFactorService(UserAccountRepository users, BackupCodeRepository backupCodes, PasswordEncoder passwordEncoder, TotpSecretCipher cipher, AuditService audit,
                            @Value("${shop.two-factor.required:false}") boolean required)
    {
        this.required = required;
        this.users = users;
        this.backupCodes = backupCodes;
        this.passwordEncoder = passwordEncoder;
        this.cipher = cipher;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public TwoFactorStatusResponse status(Long accountId)
    {
        boolean enabled = users.findById(accountId).map(UserAccount::isTotpEnabled).orElse(false);
        return new TwoFactorStatusResponse(enabled, required, enabled ? backupCodes.countByUserAccountIdAndUsedAtIsNull(accountId) : 0);
    }

    public TwoFactorSetupResponse setup(Long accountId, String password)
    {
        if (!cipher.isConfigured())
        {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Dvofaktorska prijava nije podešena na serveru!");
        }
        UserAccount account = lock(accountId);
        requireDisabled(account);
        checkPassword(account, password);

        byte[] secret = Totp.newSecret();
        account.setTotpSecret(cipher.encrypt(secret, accountId));
        account.setTotpLastStep(null);
        return new TwoFactorSetupResponse(Totp.base32(secret), Totp.otpauthUri(account.getEmail(), secret));
    }

    public List<String> enable(Long accountId, String code)
    {
        UserAccount account = lock(accountId);
        requireDisabled(account);
        if (account.getTotpSecret() == null)
        {
            throw new ApiException(HttpStatus.CONFLICT, "Prvo skenirajte QR kod!");
        }
        if (!matchesTotp(account, BackupCodes.normalize(code)))
        {
            throw wrongCode();
        }
        account.setTotpEnabled(true);
        audit.record(AuditAction.TWO_FACTOR_ENABLED, AuditService.user(accountId));
        return replaceBackupCodes(account);
    }

    public List<String> newBackupCodes(Long accountId, String password, String code)
    {
        UserAccount account = confirm(accountId, password, code);
        audit.record(AuditAction.BACKUP_CODES_CREATED, AuditService.user(accountId));
        return replaceBackupCodes(account);
    }

    public void disable(Long accountId, String password, String code)
    {
        UserAccount account = confirm(accountId, password, code);
        account.setTotpEnabled(false);
        account.setTotpSecret(null);
        account.setTotpLastStep(null);
        backupCodes.deleteByUser(accountId);
        audit.record(AuditAction.TWO_FACTOR_DISABLED, AuditService.user(accountId));
    }

    public boolean verify(Long accountId, String code)
    {
        UserAccount account = lock(accountId);
        String normalized = BackupCodes.normalize(code);
        if (!account.isTotpEnabled())
        {
            return false;
        }
        if (normalized.matches("[0-9]{6}"))
        {
            return matchesTotp(account, normalized);
        }
        if (backupCodes.use(accountId, BackupCodes.hash(normalized), LocalDateTime.now()) == 0)
        {
            return false;
        }
        audit.record(AuditAction.BACKUP_CODE_USED, AuditService.user(accountId));
        return true;
    }

    public static ApiException wrongCode()
    {
        return new ApiException(HttpStatus.BAD_REQUEST, WRONG_CODE, Map.of("code", WRONG_CODE));
    }

    private UserAccount confirm(Long accountId, String password, String code)
    {
        UserAccount account = lock(accountId);
        if (!account.isTotpEnabled())
        {
            throw new ApiException(HttpStatus.CONFLICT, "Dvofaktorska prijava nije uključena!");
        }
        checkPassword(account, password);
        if (!verify(accountId, code))
        {
            throw wrongCode();
        }
        return account;
    }

    private boolean matchesTotp(UserAccount account, String code)
    {
        try
        {
            OptionalLong step = Totp.matchingStep(cipher.decrypt(account.getTotpSecret(), account.getId()), code, Instant.now(), account.getTotpLastStep());
            step.ifPresent(account::setTotpLastStep);
            return step.isPresent();
        }
        catch (GeneralSecurityException e)
        {
            log.error("Tajni kljuc za nalog {} ne moze da se procita, proverite TOTP_KEY", account.getId());
            return false;
        }
    }

    private List<String> replaceBackupCodes(UserAccount account)
    {
        backupCodes.deleteByUser(account.getId());
        List<String> codes = BackupCodes.generate();
        backupCodes.saveAll(codes.stream().map(code -> new BackupCode(account, BackupCodes.hash(code))).toList());
        return codes;
    }

    private void checkPassword(UserAccount account, String password)
    {
        if (!passwordEncoder.matches(password, account.getPasswordHash()))
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lozinka nije tačna!", Map.of("password", "Lozinka nije tačna!"));
        }
    }

    private static void requireDisabled(UserAccount account)
    {
        if (account.isTotpEnabled())
        {
            throw new ApiException(HttpStatus.CONFLICT, "Dvofaktorska prijava je već uključena!");
        }
    }

    private UserAccount lock(Long accountId)
    {
        return users.findForUpdate(accountId)
                .filter(account -> account.isActive() && account.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!"));
    }
}
