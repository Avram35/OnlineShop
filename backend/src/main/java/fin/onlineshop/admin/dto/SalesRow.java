package fin.onlineshop.admin.dto;

import java.math.BigDecimal;

// Jedan mesec u izvestaju o prodaji. month = "2026-11"; net = paid - refunded.
public record SalesRow(String month, BigDecimal paid, BigDecimal refunded, BigDecimal net, long orders) {
}
