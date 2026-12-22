package fin.onlineshop.auth.dto;

public record TwoFactorRequiredResponse(boolean twoFactorRequired) implements LoginResult {
}
