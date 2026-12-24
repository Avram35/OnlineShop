package fin.onlineshop.auth.dto;

public sealed interface LoginResult permits UserResponse, TwoFactorRequiredResponse {
}
