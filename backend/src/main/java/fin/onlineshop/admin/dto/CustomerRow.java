package fin.onlineshop.admin.dto;

import java.math.BigDecimal;

// Kupci sa najvecom potrosnjom. spent = zbir ukupnih iznosa porudzbina (sa postarinom).
public record CustomerRow(Long userId, String firstName, String lastName, String email, long orders, BigDecimal spent) {
}
