package io.github.flaxcoder.devnotes.controllers.api;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

/**
 * Trasforma le eccezioni in risposte JSON uniformi:
 * { timestamp, status, message, path [, violations] }.
 *
 * Regola: al client arrivano solo messaggi pensati per l'utente;
 * i dettagli tecnici (stack trace, messaggi del database) vanno solo nei log.
 */
@RestControllerAdvice
public class ExceptionHandling {

    private static final Logger log = LoggerFactory.getLogger(ExceptionHandling.class);

    /** Errori "voluti" dal codice: 403, 404, 409... con un messaggio per l'utente. */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatus(
            ResponseStatusException ex,
            HttpServletRequest req
    ) {
        // es. Retry-After sui 429 di LoginProtection
        return ResponseEntity.status(ex.getStatusCode())
                .headers(ex.getHeaders())
                .body(base(req, ex.getStatusCode().value(), ex.getReason()));
    }

    /** Login con credenziali sbagliate (o utente inesistente): 401, senza dire quale delle due. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> handleAuthentication(
            AuthenticationException ex,
            HttpServletRequest req
    ) {
        return respond(req, HttpStatus.UNAUTHORIZED, "Credenziali non valide");
    }

    /** @Valid su un @RequestBody fallito: 400 con l'elenco dei campi non validi. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidBody(
            MethodArgumentNotValidException ex,
            HttpServletRequest req
    ) {
        List<Map<String, String>> violations = ex.getBindingResult().getFieldErrors()
                .stream()
                .map(fe -> violation(fe.getField(), fe.getDefaultMessage()))
                .toList();

        String message = violations.isEmpty() ? "Dati non validi" : violations.get(0).get("message");
        return respondWithViolations(req, message, violations);
    }

    /** Corpo della richiesta illeggibile (JSON malformato) o parametro del tipo sbagliato (es. id="abc"). */
    @ExceptionHandler({ HttpMessageNotReadableException.class, TypeMismatchException.class })
    public ResponseEntity<Map<String, Object>> handleBadRequest(
            Exception ex,
            HttpServletRequest req
    ) {
        return respond(req, HttpStatus.BAD_REQUEST, "Richiesta non valida");
    }

    /** Validazione delle entità al salvataggio (es. @Size su Article). */
    @ExceptionHandler(TransactionSystemException.class)
    public ResponseEntity<Map<String, Object>> handleTransaction(
            TransactionSystemException ex,
            HttpServletRequest req
    ) {
        if (rootCause(ex) instanceof ConstraintViolationException cve) {
            List<Map<String, String>> violations = cve.getConstraintViolations()
                    .stream()
                    .map(this::toViolation)
                    .toList();

            String message = violations.isEmpty() ? "Dati non validi" : violations.get(0).get("message");
            return respondWithViolations(req, message, violations);
        }

        return handleUnexpected(ex, req);
    }

    /** Vincolo del database violato (valore duplicato, riga ancora collegata ad altre...). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrity(
            DataIntegrityViolationException ex,
            HttpServletRequest req
    ) {
        log.warn("Vincolo DB violato su {}: {}", req.getRequestURI(), rootCause(ex).getMessage());
        return respond(req, HttpStatus.CONFLICT,
                "Operazione non consentita: i dati sono in conflitto con quelli esistenti");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(
            Exception ex,
            HttpServletRequest req
    ) {
        // Eccezioni di Spring MVC che hanno già un codice HTTP sensato:
        // JSON malformato (400), parametro mancante (400), metodo non supportato (405)...
        if (ex instanceof ErrorResponse errorResponse) {
            return respond(req, errorResponse.getStatusCode(), errorResponse.getBody().getDetail());
        }

        return handleUnexpected(ex, req);
    }

    /** Errore non previsto: lo stack trace va nei log, al client un messaggio generico. */
    private ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Errore non gestito su {} {}", req.getMethod(), req.getRequestURI(), ex);
        return respond(req, HttpStatus.INTERNAL_SERVER_ERROR, "Errore interno");
    }

    private ResponseEntity<Map<String, Object>> respond(HttpServletRequest req, HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(base(req, status.value(), message));
    }

    private ResponseEntity<Map<String, Object>> respondWithViolations(
            HttpServletRequest req, String message, List<Map<String, String>> violations) {
        Map<String, Object> body = base(req, HttpStatus.BAD_REQUEST.value(), message);
        body.put("violations", violations);
        return ResponseEntity.badRequest().body(body);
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
        return violation(v.getPropertyPath().toString(), v.getMessage());
    }

    private static Map<String, String> violation(String field, String message) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("field", field);
        m.put("message", message);
        return m;
    }
}
