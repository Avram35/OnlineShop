package fin.onlineshop.auth.dto;

public record TwoFactorStatusResponse(boolean enabled, boolean required, long backupCodesLeft) {
}
