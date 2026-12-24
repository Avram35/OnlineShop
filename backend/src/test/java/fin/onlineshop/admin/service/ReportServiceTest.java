package fin.onlineshop.admin.service;

import fin.onlineshop.admin.dto.SalesRow;
import fin.onlineshop.admin.service.ReportService.Range;
import fin.onlineshop.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReportServiceTest {

    private static final LocalDate MARCH_15 = LocalDate.of(2026, 3, 15);

    private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    private final ReportService reports = new ReportService(jdbc);

    @Test
    void missingStartMeansTwelveMonthsIncludingLast()
    {
        assertThat(ReportService.range(null, MARCH_15)).isEqualTo(new Range(LocalDate.of(2025, 4, 1), MARCH_15));
    }

    @Test
    void missingDatesEndToday()
    {
        LocalDate before = LocalDate.now();
        Range range = ReportService.range(null, null);
        assertThat(range.to()).isBetween(before, LocalDate.now());
        assertThat(range.from()).isEqualTo(YearMonth.from(range.to()).minusMonths(11).atDay(1));
    }

    @Test
    void startMayEqualEndButNotFollowIt()
    {
        assertThat(ReportService.range(MARCH_15, MARCH_15)).isEqualTo(new Range(MARCH_15, MARCH_15));
        assertThatThrownBy(() -> ReportService.range(MARCH_15.plusDays(1), MARCH_15)).isInstanceOf(ApiException.class);
    }

    @Test
    void periodIsAtMostTenYears()
    {
        assertThat(ReportService.range(MARCH_15.minusYears(10), MARCH_15).from()).isEqualTo(LocalDate.of(2016, 3, 15));
        assertThatThrownBy(() -> ReportService.range(MARCH_15.minusYears(10).minusDays(1), MARCH_15)).isInstanceOf(ApiException.class);
    }

    @Test
    void limitIsTenUnlessGiven()
    {
        assertThat(ReportService.limit(null)).isEqualTo(10);
        assertThat(ReportService.limit(1)).isEqualTo(1);
        assertThat(ReportService.limit(50)).isEqualTo(50);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 51})
    void limitOutsideRangeIsRejected(int limit)
    {
        assertThatThrownBy(() -> ReportService.limit(limit)).isInstanceOf(ApiException.class);
    }

    @Test
    void salesFillEmptyMonthsAndSubtractRefunds() throws Exception
    {
        ResultSet paid = mock(ResultSet.class);
        when(paid.getString("Month")).thenReturn("2025-12");
        when(paid.getBigDecimal("Paid")).thenReturn(new BigDecimal("1000.5"));
        when(paid.getLong("Orders")).thenReturn(2L);
        returnRow("FROM Payment", paid);
        ResultSet refunded = mock(ResultSet.class);
        when(refunded.getString("Month")).thenReturn("2026-01");
        when(refunded.getBigDecimal("Refunded")).thenReturn(new BigDecimal("200"));
        returnRow("FROM Refund", refunded);

        List<SalesRow> rows = reports.sales(new Range(LocalDate.of(2025, 11, 30), LocalDate.of(2026, 1, 1)));

        assertThat(rows).containsExactly(
                row("2025-11", "0.00", "0.00", "0.00", 0),
                row("2025-12", "1000.50", "0.00", "1000.50", 2),
                row("2026-01", "0.00", "200.00", "-200.00", 0));
    }

    @Test
    void lastDayIsCountedWhole()
    {
        reports.sales(new Range(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)));

        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(jdbc).query(contains("FROM Payment"), params.capture(), any(RowCallbackHandler.class));
        assertThat(params.getValue().getValue("start")).isEqualTo(LocalDateTime.of(2026, 2, 1, 0, 0));
        assertThat(params.getValue().getValue("end")).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
    }

    private void returnRow(String sql, ResultSet row)
    {
        doAnswer(call -> {
            call.getArgument(2, RowCallbackHandler.class).processRow(row);
            return null;
        }).when(jdbc).query(contains(sql), any(SqlParameterSource.class), any(RowCallbackHandler.class));
    }

    private static SalesRow row(String month, String paid, String refunded, String net, long orders)
    {
        return new SalesRow(month, new BigDecimal(paid), new BigDecimal(refunded), new BigDecimal(net), orders);
    }
}
