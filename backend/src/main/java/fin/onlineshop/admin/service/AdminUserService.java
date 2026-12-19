package fin.onlineshop.admin.service;

import fin.onlineshop.admin.dto.AdminUserFilter;
import fin.onlineshop.admin.dto.AdminUserResponse;
import fin.onlineshop.auth.entity.Role;
import fin.onlineshop.auth.entity.UserAccount;
import fin.onlineshop.auth.repository.UserAccountRepository;
import fin.onlineshop.common.ApiException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Korisnici za admina: lista, promena uloge, deaktivacija.
// Uvek mora ostati bar jedan aktivan administrator, i kad admin menja samog sebe.
// Promena uloge ili deaktivacija odjavljuje tog korisnika (SessionCheckFilter).
@Service
public class AdminUserService {

    private static final String LAST_ADMIN = "Mora ostati bar jedan aktivan administrator!";

    private final UserAccountRepository users;

    public AdminUserService(UserAccountRepository users)
    {
        this.users = users;
    }

    // najnoviji prvi; redosled ne bira klijent (da se ne sortira po kolonama kao sto je hes lozinke)
    @Transactional(readOnly = true)
    public Page<AdminUserResponse> list(AdminUserFilter filter, Pageable pageable)
    {
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
        return users.findAll(matching(filter), newestFirst).map(AdminUserResponse::of);
    }

    @Transactional
    public AdminUserResponse changeRole(Long id, Role role)
    {
        List<UserAccount> activeAdmins = users.lockActiveAdmins(); // uvek prvo admini, pa korisnik: isti redosled zakljucavanja
        UserAccount account = find(id);

        if (role != Role.ADMIN && activeAdmins.contains(account) && activeAdmins.size() <= 1)
        {
            throw new ApiException(HttpStatus.CONFLICT, LAST_ADMIN);
        }
        account.setRole(role);
        return AdminUserResponse.of(account);
    }

    @Transactional
    public AdminUserResponse setActive(Long id, boolean active)
    {
        List<UserAccount> activeAdmins = users.lockActiveAdmins();
        UserAccount account = find(id);

        if (!active && activeAdmins.contains(account) && activeAdmins.size() <= 1)
        {
            throw new ApiException(HttpStatus.CONFLICT, LAST_ADMIN);
        }
        account.setActive(active);
        return AdminUserResponse.of(account);
    }

    // obrisani (anonimizovani) nalozi se ne prikazuju i ne menjaju
    private UserAccount find(Long id)
    {
        return users.findForUpdate(id)
                .filter(account -> account.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Korisnik ne postoji!"));
    }

    private static Specification<UserAccount> matching(AdminUserFilter filter)
    {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.isNull(root.get("deletedAt")));

            if (filter.q() != null && !filter.q().isBlank())
            {
                String pattern = "%" + escapeLike(filter.q().trim().toLowerCase(Locale.ROOT)) + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("firstName")), pattern, '\\'),
                        cb.like(cb.lower(root.get("lastName")), pattern, '\\'),
                        cb.like(cb.lower(root.get("email")), pattern, '\\')));
            }
            if (filter.role() != null)
            {
                where.add(cb.equal(root.get("role"), filter.role()));
            }
            if (filter.active() != null)
            {
                where.add(cb.equal(root.get("active"), filter.active()));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    // % i _ iz pretrage su obicni znaci, ne dzokeri
    private static String escapeLike(String text)
    {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
