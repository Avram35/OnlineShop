import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Simulirani provajder placanja karticom.
// Za MVP: svako placanje je nasumicno odobreno ili odbijeno, 50/50. Posle MVP-a bice pravila po kartici.
//
// POST /payments  {"orderNumber","amount","cardNumber",...}
//   -> 200 {"transactionId": "tx_...", "status": "APPROVED"}
//   -> 200 {"transactionId": "tx_...", "status": "DECLINED", "reason": "kartica je odbijena"}
// GET /health -> 200 ok
//
// Broj kartice se nigde ne cuva i u logu se vide samo poslednje 4 cifre.
public class PaymentProvider {

    public static void main(String[] args) throws IOException
    {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8090"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/health", exchange -> send(exchange, 200, "ok"));
        server.createContext("/payments", PaymentProvider::handlePayment);
        server.start();
        System.out.println("payment-provider slusa na portu " + port);
    }

    private static void handlePayment(HttpExchange exchange) throws IOException
    {
        if (!"POST".equals(exchange.getRequestMethod()) || !"/payments".equals(exchange.getRequestURI().getPath()))
        {
            send(exchange, 404, "{\"message\":\"Nepoznata putanja\"}");
            return;
        }

        String body;
        try (InputStream in = exchange.getRequestBody())
        {
            body = new String(in.readNBytes(10_000), StandardCharsets.UTF_8);
        }

        String orderNumber = text(body, "orderNumber");
        String card = text(body, "cardNumber");
        if (orderNumber == null || card == null)
        {
            send(exchange, 400, "{\"message\":\"Nedostaju podaci\"}");
            return;
        }

        String transactionId = "tx_" + UUID.randomUUID().toString().replace("-", "");
        String last4 = card.length() >= 4 ? card.substring(card.length() - 4) : "????";

        if (ThreadLocalRandom.current().nextBoolean())
        {
            System.out.printf("APPROVED %s %s **** %s%n", transactionId, orderNumber, last4);
            send(exchange, 200, "{\"transactionId\":\"" + transactionId + "\",\"status\":\"APPROVED\"}");
        }
        else
        {
            System.out.printf("DECLINED %s %s **** %s%n", transactionId, orderNumber, last4);
            send(exchange, 200, "{\"transactionId\":\"" + transactionId + "\",\"status\":\"DECLINED\",\"reason\":\"kartica je odbijena\"}");
        }
    }

    private static String text(String json, String field)
    {
        Matcher m = Pattern.compile("\"" + field + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static void send(HttpExchange exchange, int status, String body) throws IOException
    {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", body.startsWith("{") ? "application/json" : "text/plain");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody())
        {
            out.write(bytes);
        }
    }
}
