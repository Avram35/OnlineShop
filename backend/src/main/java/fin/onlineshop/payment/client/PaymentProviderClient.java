package fin.onlineshop.payment.client;

import fin.onlineshop.payment.dto.CardRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;

// Poziv simuliranog provajdera placanja (payment-provider, POST /payments).
// Kratki rokovi: dok cekamo provajdera, porudzbina je zakljucana, pa ne sme da visi.
// Broj kartice i CVC se ne loguju ni kada poziv padne.
@Component
public class PaymentProviderClient {

    private static final Logger log = LoggerFactory.getLogger(PaymentProviderClient.class);

    private final RestClient rest;

    public PaymentProviderClient(@Value("${shop.payment-provider.url}") String baseUrl)
    {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.rest = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public ProviderResult charge(String orderNumber, BigDecimal amount, CardRequest card)
    {
        ProviderRequest body = new ProviderRequest(orderNumber, amount, card.digits(), card.holderName().strip(),
                card.expiryMonth(), card.expiryYear(), card.cvc());
        try
        {
            ProviderResponse response = rest.post()
                    .uri("/payments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(ProviderResponse.class);

            if (response == null || response.transactionId() == null || response.transactionId().isBlank())
            {
                log.warn("Provajder placanja vratio prazan odgovor za porudzbinu {}", orderNumber);
                return ProviderResult.unavailable();
            }
            return "APPROVED".equals(response.status())
                    ? ProviderResult.approved(response.transactionId())
                    : ProviderResult.declined(response.transactionId(), response.reason());
        }
        catch (RestClientException e)
        {
            // samo vrsta greske, bez poruke: poruka moze da sadrzi telo zahteva
            log.warn("Provajder placanja nije dostupan za porudzbinu {}: {}", orderNumber, e.getClass().getSimpleName());
            return ProviderResult.unavailable();
        }
    }

    // sta saljemo provajderu; toString bez kartice
    record ProviderRequest(String orderNumber, BigDecimal amount, String cardNumber, String holderName, Integer expiryMonth, Integer expiryYear, String cvc) {
        @Override
        public String toString() { return "ProviderRequest[" + orderNumber + ", " + amount + ", ****]"; }
    }

    // sta provajder vraca: {"transactionId": "tx_...", "status": "APPROVED" | "DECLINED", "reason": "..."}
    record ProviderResponse(String transactionId, String status, String reason) {
    }
}
