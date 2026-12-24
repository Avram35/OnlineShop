package fin.onlineshop.mail;

public record Email(String to, String subject, String text) {

    @Override
    public String toString()
    {
        return "Email[" + subject + "]";
    }
}
