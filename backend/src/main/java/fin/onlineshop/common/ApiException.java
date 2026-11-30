package fin.onlineshop.common;

import org.springframework.http.HttpStatus;

import java.util.Map;

// Greska koju servis baca kada zna tacan status i poruku (409, 401, 404...).
// GlobalExceptionHandler je pretvara u ApiError.
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, String> fields;

    public ApiException(HttpStatus status, String message)
    {
        this(status, message, Map.of());
    }

    public ApiException(HttpStatus status, String message, Map<String, String> fields) 
    {
        super(message);
        this.status = status;
        this.fields = fields;
    }

    public HttpStatus getStatus() { return status; }

    public Map<String, String> getFields() { return fields; }
}
