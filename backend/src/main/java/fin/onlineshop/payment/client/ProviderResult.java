package fin.onlineshop.payment.client;

// Ishod poziva provajdera: odobreno, odbijeno ili provajder nije odgovorio.
public record ProviderResult(Outcome outcome, String transactionId, String reason) {

    public enum Outcome { APPROVED, DECLINED, UNAVAILABLE }

    public static ProviderResult approved(String transactionId) { return new ProviderResult(Outcome.APPROVED, transactionId, null); }

    public static ProviderResult declined(String transactionId, String reason) { return new ProviderResult(Outcome.DECLINED, transactionId, reason); }

    public static ProviderResult unavailable() { return new ProviderResult(Outcome.UNAVAILABLE, null, null); }
}
