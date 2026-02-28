package it.aulab.chronicles.controllers.api;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionSystemException;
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
                .body(base(req, ex.getReason()));
    }

    @ExceptionHandler(TransactionSystemException.class)
    public ResponseEntity<Map<String, Object>> handleTransaction(
            TransactionSystemException ex,
            HttpServletRequest req
    ) {
        Throwable root = rootCause(ex);

        // 1) Bean Validation (la più probabile nel tuo caso)
        if (root instanceof ConstraintViolationException cve) {
            Map<String, Object> body = base(req, "Validation failed");
            body.put("error", root.getMessage());

            List<Map<String, String>> violations = cve.getConstraintViolations()
                    .stream()
                    .map(this::toViolation)
                    .toList();

            body.put("violations", violations);

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
        }

        // 2) altro (fallback)
        Map<String, Object> body = base(req, "Errore database");
        body.put("error", root != null ? root.getMessage() : ex.getMessage());

        // stampa in console l’errore vero
        ex.printStackTrace();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(
            Exception ex,
            HttpServletRequest req
    ) {
        ex.printStackTrace();
        Map<String, Object> body = base(req, "Errore interno");
        body.put("error", ex.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    // ---------------- helpers ----------------

    private Map<String, Object> base(HttpServletRequest req, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", 400);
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
