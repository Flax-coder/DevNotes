package it.aulab.chronicles.controllers.api;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class ExceptionHandling {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatus(
            ResponseStatusException ex,
            HttpServletRequest req
    ) {
        return ResponseEntity
                .status(ex.getStatusCode())
                .body(base(req, ex.getStatusCode().value(), ex.getReason()));
    }

    /** @Valid su un @RequestBody fallito: 400 con l'elenco dei campi non validi. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidBody(
            MethodArgumentNotValidException ex,
            HttpServletRequest req
    ) {
        List<Map<String, String>> violations = ex.getBindingResult().getFieldErrors()
                .stream()
                .map(fe -> {
                    Map<String, String> m = new LinkedHashMap<>();
                    m.put("field", fe.getField());
                    m.put("message", fe.getDefaultMessage());
                    return m;
                })
                .toList();

        String message = violations.isEmpty()
                ? "Dati non validi"
                : violations.get(0).get("message");

        Map<String, Object> body = base(req, 400, message);
        body.put("violations", violations);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(TransactionSystemException.class)
    public ResponseEntity<Map<String, Object>> handleTransaction(
            TransactionSystemException ex,
            HttpServletRequest req
    ) {
        Throwable root = rootCause(ex);

        if (root instanceof ConstraintViolationException cve) {
            Map<String, Object> body = base(req, 400, "Validation failed");
            body.put("error", root.getMessage());

            List<Map<String, String>> violations = cve.getConstraintViolations()
                    .stream()
                    .map(this::toViolation)
                    .toList();

            body.put("violations", violations);

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
        }

        Map<String, Object> body = base(req, 400, "Errore database");
        body.put("error", root != null ? root.getMessage() : ex.getMessage());

        ex.printStackTrace();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(
            Exception ex,
            HttpServletRequest req
    ) {
        ex.printStackTrace();
        Map<String, Object> body = base(req, 500, "Errore interno");
        body.put("error", ex.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    private Map<String, Object> base(HttpServletRequest req, int status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status);
        body.put("message", message);
        body.put("path", req.getRequestURI());
        return body;
    }

    private Throwable rootCause(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur;
    }

    private Map<String, String> toViolation(ConstraintViolation<?> v) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("field", v.getPropertyPath().toString());
        m.put("message", v.getMessage());
        m.put("invalidValue", String.valueOf(v.getInvalidValue()));
        return m;
    }
}
