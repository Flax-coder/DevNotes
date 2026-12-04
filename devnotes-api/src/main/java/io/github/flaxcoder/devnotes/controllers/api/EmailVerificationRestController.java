package io.github.flaxcoder.devnotes.controllers.api;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.flaxcoder.devnotes.dtos.api.ConfirmEmailRequest;
import io.github.flaxcoder.devnotes.dtos.api.ForgotPasswordRequest;
import io.github.flaxcoder.devnotes.services.EmailVerificationService;
import io.github.flaxcoder.devnotes.services.LoginProtection;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** Conferma dell'email, accessibile senza login (sotto /api/auth/**). */
@RestController
@RequestMapping("/api/auth/email")
public class EmailVerificationRestController {

    private final EmailVerificationService service;
    private final LoginProtection loginProtection;

    public EmailVerificationRestController(EmailVerificationService service, LoginProtection loginProtection) {
        this.service = service;
        this.loginProtection = loginProtection;
    }

    /** Apre il link ricevuto: { result: "VERIFIED" | "EMAIL_CHANGED" }, 400 se non valido o scaduto. */
    @PostMapping("/confirm")
    public Map<String, String> confirm(@Valid @RequestBody ConfirmEmailRequest body) {
        return Map.of("result", service.confirm(body.token()).name());
    }

    /** Rimanda il link di conferma. Risponde sempre 202, che l'email esista o no. */
    @PostMapping("/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resend(@Valid @RequestBody ForgotPasswordRequest body, HttpServletRequest request) {
        loginProtection.checkAndRecordResend(request.getRemoteAddr());
        service.resend(body.email());
    }
}
