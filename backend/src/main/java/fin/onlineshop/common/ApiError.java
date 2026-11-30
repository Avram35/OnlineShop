package fin.onlineshop.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(String message, Map<String, String> fields) {

    public ApiError(String message) 
    {
        this(message, Map.of());
    }
}
