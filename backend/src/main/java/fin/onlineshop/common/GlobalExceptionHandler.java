package fin.onlineshop.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.LinkedHashMap;
import java.util.Map;

// Sve greske iz kontrolera izlaze u obliku ApiError. Klijent nikad ne vidi stack trace.
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApi(ApiException e) 
    {
        return ResponseEntity.status(e.getStatus()).body(new ApiError(e.getMessage(), e.getFields()));
    }

    // @Valid na telu zahteva: 400 sa porukom za svako polje
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException e) 
    {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) 
        {
            String message = error.isBindingFailure() ? "Neispravna vrednost!" : error.getDefaultMessage();
            fields.putIfAbsent(error.getField(), message);
        }
        return ResponseEntity.badRequest().body(new ApiError("Proverite unete podatke!", fields));
    }

    // telo nije ispravan JSON
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException e) 
    {
        return ResponseEntity.badRequest().body(new ApiError("Neispravan zahtev!"));
    }

    // ID u putanji nije broj (/api/orders/abc) ili nepoznat status (?status=NESTO). Bez ovoga: 500 i stack trace u logu.
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException e)
    {
        return ResponseEntity.badRequest().body(new ApiError("Neispravan zahtev!"));
    }

    // upload veci od spring.servlet.multipart (2 MB): odbijen pre kontrolera, ista poruka kao provera u ProductImageStorage
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> handleTooLarge(MaxUploadSizeExceededException e)
    {
        return ResponseEntity.badRequest().body(new ApiError("Proverite unete podatke!", Map.of("file", "Slika može imati najviše 2 MB!")));
    }

    // UNIQUE ili CHECK u bazi (npr. dva ista emaila u istom trenutku)
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> handleConstraint(DataIntegrityViolationException e) 
    {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("Podatak nije sačuvan jer već postoji!"));
    }

    // @PreAuthorize i slicno: inace bi ih uhvatio handler za Exception i vratio 500
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException e) 
    {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiError("Nemate pravo pristupa!"));
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiError> handleAuthentication(AuthenticationException e) 
    {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError("Niste prijavljeni!"));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleOther(Exception e) 
    {
        // Spring-ove greske koje vec znaju svoj status (404, 405...)
        if (e instanceof ErrorResponse errorResponse) 
        {
            HttpStatus status = HttpStatus.valueOf(errorResponse.getStatusCode().value());
            return ResponseEntity.status(status).body(new ApiError(status.is4xxClientError() ? "Neispravan zahtev!" : "Došlo je do greške. Pokušajte ponovo!"));
        }
        log.error("Neocekivana greska", e);
        return ResponseEntity.internalServerError().body(new ApiError("Došlo je do greške. Pokušajte ponovo!"));
    }
}
