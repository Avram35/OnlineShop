package fin.onlineshop.payment.controller;

import fin.onlineshop.auth.security.CurrentUser;
import fin.onlineshop.common.ApiError;
import fin.onlineshop.payment.dto.PaymentRequest;
import fin.onlineshop.payment.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Placanje porudzbine. Gost i kupac; vlasnistvo proverava PaymentService (isto kao za pregled).
// 200 -> porudzbina (status PROCESSING), 402 -> kartica odbijena, 503 -> provajder ne odgovara,
// 409 -> vec placena, otkazana, istekla, ili ista transakcija drugi put.
@RestController
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService)
    {
        this.paymentService = paymentService;
    }

    @PostMapping("/api/orders/{id}/payment")
    public ResponseEntity<?> pay(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id, @Valid @RequestBody PaymentRequest body, HttpServletRequest request)
    {
        PaymentService.Result result = paymentService.pay(user, id, body, request);
        if (result.status() == HttpStatus.OK)
        {
            return ResponseEntity.ok(result.order());
        }
        return ResponseEntity.status(result.status()).body(new ApiError(result.message()));
    }
}
