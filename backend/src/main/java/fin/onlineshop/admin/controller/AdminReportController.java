package fin.onlineshop.admin.controller;

import fin.onlineshop.admin.dto.CustomerRow;
import fin.onlineshop.admin.dto.ProductSalesRow;
import fin.onlineshop.admin.dto.SalesRow;
import fin.onlineshop.admin.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

// Izvestaji. Samo ADMIN. ?from=2026-01-01&to=2026-12-31 (oba ukljucena); pogresan datum -> 400.
@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController {

    private final ReportService reportService;

    public AdminReportController(ReportService reportService)
    {
        this.reportService = reportService;
    }

    @GetMapping("/sales")
    public List<SalesRow> sales(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to)
    {
        return reportService.sales(ReportService.range(from, to));
    }

    @GetMapping("/products")
    public List<ProductSalesRow> products(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                          @RequestParam(required = false) Integer limit)
    {
        return reportService.products(ReportService.range(from, to), ReportService.limit(limit));
    }

    @GetMapping("/customers")
    public List<CustomerRow> customers(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                       @RequestParam(required = false) Integer limit)
    {
        return reportService.customers(ReportService.range(from, to), ReportService.limit(limit));
    }
}
