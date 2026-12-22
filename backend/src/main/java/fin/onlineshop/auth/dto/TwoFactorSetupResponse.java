package fin.onlineshop.auth.dto;

public record TwoFactorSetupResponse(String secret, String otpauthUri) {
}
