package fin.onlineshop.auth.dto;

public record TwoFactorStatusResponse(boolean enabled, long backupCodesLeft) {
}
