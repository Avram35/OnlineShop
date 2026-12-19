package fin.onlineshop.admin.service;

import fin.onlineshop.admin.dto.CustomerRow;
import fin.onlineshop.admin.dto.ProductSalesRow;
import fin.onlineshop.admin.dto.SalesRow;
import fin.onlineshop.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Izvestaji za admina. Samo citanje; sve vrednosti idu kao parametri upita.
// from i to su ukljuceni; kad se ne posalju, poslednjih 12 meseci (ovaj mesec i 11 pre njega).
@Service
@Transactional(readOnly = true)
public class ReportService {

    // porudzbine koje se racunaju za proizvode i kupce: bez neplacenih (CREATED), otkazanih i vracenih
    private static final List<String> COUNTED = List.of("PROCESSING", "SHIPPED", "DELIVERED");
    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;
    private static final int MAX_YEARS = 10;

    private final NamedParameterJdbcTemplate jdbc;

    public ReportService(NamedParameterJdbcTemplate jdbc)
    {
        this.jdbc = jdbc;
    }

    public record Range(LocalDate from, LocalDate to) { }

    public static Range range(LocalDate from, LocalDate to)
    {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : YearMonth.from(end).minusMonths(11).atDay(1);
        if (start.isAfter(end))
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Početni datum je posle krajnjeg!", Map.of("from", "Početni datum je posle krajnjeg!"));
        }
        if (start.plusYears(MAX_YEARS).isBefore(end))
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Period može biti najviše " + MAX_YEARS + " godina!", Map.of("from", "Period može biti najviše " + MAX_YEARS + " godina!"));
        }
        return new Range(start, end);
    }

    public static int limit(Integer limit)
    {
        if (limit == null)
        {
            return DEFAULT_LIMIT;
        }
        if (limit < 1 || limit > MAX_LIMIT)
        {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proverite unete podatke!", Map.of("limit", "Od 1 do " + MAX_LIMIT + "!"));
        }
        return limit;
    }

    // po mesecima, stariji prvi; meseci bez prodaje imaju nule (lakse za grafikon)
    public List<SalesRow> sales(Range range)
    {
        MapSqlParameterSource params = period(range);

        Map<String, BigDecimal> paid = new HashMap<>();
        Map<String, Long> orders = new HashMap<>();
        jdbc.query("""
                SELECT DATE_FORMAT(CreatedAt, '%Y-%m') AS Month, SUM(Amount) AS Paid, COUNT(DISTINCT CustomerOrderId) AS Orders
                FROM Payment
                WHERE Successful = TRUE AND CreatedAt >= :start AND CreatedAt < :end
                GROUP BY Month
                """, params, rs -> {
            paid.put(rs.getString("Month"), rs.getBigDecimal("Paid"));
            orders.put(rs.getString("Month"), rs.getLong("Orders"));
        });

        Map<String, BigDecimal> refunded = new HashMap<>();
        jdbc.query("""
                SELECT DATE_FORMAT(CreatedAt, '%Y-%m') AS Month, SUM(Amount) AS Refunded
                FROM Refund
                WHERE CreatedAt >= :start AND CreatedAt < :end
                GROUP BY Month
                """, params, rs -> {
            refunded.put(rs.getString("Month"), rs.getBigDecimal("Refunded"));
        });

        List<SalesRow> rows = new ArrayList<>();
        for (YearMonth month = YearMonth.from(range.from()); !month.isAfter(YearMonth.from(range.to())); month = month.plusMonths(1))
        {
            String key = month.toString(); // 2026-11
            BigDecimal p = money(paid.get(key));
            BigDecimal r = money(refunded.get(key));
            rows.add(new SalesRow(key, p, r, p.subtract(r), orders.getOrDefault(key, 0L)));
        }
        return rows;
    }

    // najvise prodatih prvi; naziv je trenutni naziv iz kataloga
    public List<ProductSalesRow> products(Range range, int limit)
    {
        MapSqlParameterSource params = period(range).addValue("statuses", COUNTED).addValue("limit", limit);
        return jdbc.query("""
                SELECT oi.ProductId, p.Name, SUM(oi.Quantity) AS Quantity, SUM(oi.Price * oi.Quantity) AS Revenue
                FROM OrderItem oi
                JOIN CustomerOrder o ON o.Id = oi.CustomerOrderId
                JOIN Product p ON p.Id = oi.ProductId
                WHERE o.Status IN (:statuses) AND o.CreatedAt >= :start AND o.CreatedAt < :end
                GROUP BY oi.ProductId, p.Name
                ORDER BY Quantity DESC, Revenue DESC, oi.ProductId
                LIMIT :limit
                """, params, (rs, i) -> new ProductSalesRow(rs.getLong("ProductId"), rs.getString("Name"), rs.getLong("Quantity"), money(rs.getBigDecimal("Revenue"))));
    }

    // najveca potrosnja prvi; samo kupci sa nalogom (gosti nemaju UserAccountId)
    public List<CustomerRow> customers(Range range, int limit)
    {
        MapSqlParameterSource params = period(range).addValue("statuses", COUNTED).addValue("limit", limit);
        return jdbc.query("""
                SELECT u.Id, u.FirstName, u.LastName, u.Email, COUNT(o.Id) AS Orders, SUM(o.Total) AS Spent
                FROM CustomerOrder o
                JOIN UserAccount u ON u.Id = o.UserAccountId
                WHERE o.Status IN (:statuses) AND o.CreatedAt >= :start AND o.CreatedAt < :end
                GROUP BY u.Id, u.FirstName, u.LastName, u.Email
                ORDER BY Spent DESC, Orders DESC, u.Id
                LIMIT :limit
                """, params, (rs, i) -> new CustomerRow(rs.getLong("Id"), rs.getString("FirstName"), rs.getString("LastName"),
                rs.getString("Email"), rs.getLong("Orders"), money(rs.getBigDecimal("Spent"))));
    }


    private static MapSqlParameterSource period(Range range)
    {
        return new MapSqlParameterSource()
                .addValue("start", range.from().atStartOfDay())
                .addValue("end", range.to().plusDays(1).atStartOfDay());
    }

    private static BigDecimal money(BigDecimal value)
    {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
