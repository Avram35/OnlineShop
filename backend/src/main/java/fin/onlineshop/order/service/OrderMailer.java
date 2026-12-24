package fin.onlineshop.order.service;

import fin.onlineshop.mail.Email;
import fin.onlineshop.order.entity.CustomerOrder;
import fin.onlineshop.order.entity.OrderItem;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;

@Component
public class OrderMailer {

    private final ApplicationEventPublisher events;
    private final String frontendUrl;
    private final int returnDays;

    public OrderMailer(ApplicationEventPublisher events, @Value("${shop.frontend-url}") String frontendUrl, @Value("${shop.return-days}") int returnDays)
    {
        this.events = events;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        this.returnDays = returnDays;
    }

    public void confirmed(CustomerOrder order, boolean cashOnDelivery)
    {
        StringBuilder text = new StringBuilder("Primili smo vašu porudžbinu " + order.getNumber() + ".\n\n");
        for (OrderItem item : order.getItems())
        {
            text.append(item.getQuantity()).append(" x ").append(item.getName()).append(": ").append(money(item.getAmount())).append('\n');
        }
        text.append("Dostava: ").append(money(order.getShippingFee())).append('\n');
        text.append("Ukupno: ").append(money(order.getTotal())).append("\n\n");
        text.append(cashOnDelivery ? "Plaćate kuriru, kad paket stigne." : "Porudžbina je plaćena karticom.");
        send(order, "je primljena", text.toString());
    }

    public void shipped(CustomerOrder order, String courier, String trackingNumber)
    {
        send(order, "je poslata", "Vaša porudžbina " + order.getNumber() + " je na putu.\n\nKurir: " + courier + "\nBroj za praćenje: " + trackingNumber);
    }

    public void delivered(CustomerOrder order)
    {
        send(order, "je isporučena", "Vaša porudžbina " + order.getNumber() + " je isporučena.\n\nAko vam nešto ne odgovara, povraćaj možete da zatražite u roku od " + returnDays + " dana.");
    }

    public void cancelled(CustomerOrder order)
    {
        send(order, "je otkazana", "Vaša porudžbina " + order.getNumber() + " je otkazana na vaš zahtev.");
    }

    public void cancelledByShop(CustomerOrder order, String reason, BigDecimal refunded)
    {
        String money = refunded.signum() > 0 ? "\n\nVraćen iznos: " + money(refunded) : "";
        send(order, "je otkazana", "Nažalost, morali smo da otkažemo vašu porudžbinu " + order.getNumber() + ".\n\nRazlog: " + reason + money);
    }

    public void expired(CustomerOrder order)
    {
        send(order, "je otkazana", "Vaša porudžbina " + order.getNumber() + " je otkazana, jer nije plaćena na vreme. Ako i dalje želite ove proizvode, napravite novu porudžbinu.");
    }

    public void returnApproved(CustomerOrder order)
    {
        send(order, "- povraćaj je odobren", "Povraćaj za porudžbinu " + order.getNumber() + " je odobren. Pošaljite nam robu, a novac vraćamo kad paket stigne.");
    }

    public void returnRejected(CustomerOrder order)
    {
        send(order, "- povraćaj je odbijen", "Povraćaj za porudžbinu " + order.getNumber() + " je odbijen.");
    }

    public void returned(CustomerOrder order, BigDecimal refunded)
    {
        send(order, "- povraćaj je završen", "Primili smo robu iz porudžbine " + order.getNumber() + ".\n\nVraćen iznos: " + money(refunded));
    }

    private void send(CustomerOrder order, String subject, String text)
    {
        String where = order.getUserAccount() == null
                ? "Porudžbinu možete da pratite preko njenog broja i ove email adrese: " + frontendUrl + "/pracenje"
                : "Sve svoje porudžbine vidite ovde: " + frontendUrl + "/moje-porudzbine";
        events.publishEvent(new Email(order.getCustomerEmail(), "Porudžbina " + order.getNumber() + " " + subject,
                "Zdravo,\n\n" + text + "\n\n" + where + "\n\nOnline prodavnica\n"));
    }

    private static String money(BigDecimal amount)
    {
        return String.format(Locale.GERMANY, "%,.2f RSD", amount);
    }
}
