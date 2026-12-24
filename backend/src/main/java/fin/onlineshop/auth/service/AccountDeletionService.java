package fin.onlineshop.auth.service;

import fin.onlineshop.audit.entity.AuditAction;
import fin.onlineshop.audit.service.AuditService;
import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.BackupCodeRepository;
import fin.onlineshop.auth.repository.PasswordResetTokenRepository;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.cart.repository.CartRepository;
import fin.onlineshop.common.ApiException;
import fin.onlineshop.common.Hashing;
import fin.onlineshop.order.entity.OrderStatus;
import fin.onlineshop.order.repository.CustomerOrderRepository;
import fin.onlineshop.shipping.entity.ReturnStatus;
import fin.onlineshop.shipping.repository.ReturnRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AccountDeletionService {

    private static final List<OrderStatus> OPEN_ORDERS = List.of(OrderStatus.CREATED, OrderStatus.PROCESSING, OrderStatus.SHIPPED);
    private static final List<ReturnStatus> OPEN_RETURNS = List.of(ReturnStatus.REQUESTED, ReturnStatus.APPROVED);

    private final UserAccountRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final BackupCodeRepository backupCodes;
    private final CartRepository carts;
    private final CustomerOrderRepository orders;
    private final ReturnRequestRepository returns;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public AccountDeletionService(UserAccountRepository users, PasswordResetTokenRepository resetTokens, BackupCodeRepository backupCodes, CartRepository carts,
                                  CustomerOrderRepository orders, ReturnRequestRepository returns, PasswordEncoder passwordEncoder, AuditService audit)
    {
        this.users = users;
        this.resetTokens = resetTokens;
        this.backupCodes = backupCodes;
        this.carts = carts;
        this.orders = orders;
        this.returns = returns;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional
    public void delete(Long accountId, String password)
    {
        UserAccount account = users.findForUpdate(accountId)
                .filter(a -> a.isActive() && a.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Niste prijavljeni!"));
        if (account.getRole() != Role.CUSTOMER)
        {
            throw new ApiException(HttpStatus.FORBIDDEN, "Nemate pravo pristupa!");
        }
        if (!passwordEncoder.matches(password, account.getPasswordHash()))
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lozinka nije tačna!", Map.of("password", "Lozinka nije tačna!"));
        }
        if (orders.existsByUserAccountIdAndStatusIn(accountId, OPEN_ORDERS))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Imate porudžbinu u toku. Nalog možete obrisati kad bude isporučena ili otkazana!");
        }
        if (returns.existsByOrderUserAccountIdAndStatusIn(accountId, OPEN_RETURNS))
        {
            throw new ApiException(HttpStatus.CONFLICT, "Imate povraćaj u toku. Nalog možete obrisati kad bude završen!");
        }

        String email = "deleted-" + UUID.randomUUID() + "@deleted.invalid";
        account.anonymize(email, passwordEncoder.encode(Hashing.newToken()));
        orders.anonymizeByUser(accountId, email);
        orders.clearCancelReasonsByUser(accountId);
        returns.anonymizeByUser(accountId);
        carts.deleteByUser(accountId);
        backupCodes.deleteByUser(accountId);
        resetTokens.deleteByUser(accountId);
        audit.record(AuditAction.ACCOUNT_DELETED, AuditService.user(accountId));
    }
}
