package res.restaurante.restaurante.config.api;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail responseStatus(ResponseStatusException exception) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(exception.getStatusCode(),
                exception.getReason() == null ? "La solicitud no pudo completarse" : exception.getReason());
        body.setTitle("Error de solicitud");
        body.setProperty("timestamp", Instant.now());
        return body;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException exception) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Uno o más campos no son válidos");
        body.setTitle("Error de validación");
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors())
            fields.putIfAbsent(error.getField(), error.getDefaultMessage());
        body.setProperty("fieldErrors", fields);
        body.setProperty("timestamp", Instant.now());
        return body;
    }

    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class})
    ProblemDetail badRequest(Exception exception) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "La solicitud contiene datos inválidos o mal formados");
        body.setTitle("Solicitud inválida");
        body.setProperty("timestamp", Instant.now());
        return body;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception exception) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error interno");
        body.setTitle("Error interno");
        body.setProperty("timestamp", Instant.now());
        return body;
    }
}
