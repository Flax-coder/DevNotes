package io.github.flaxcoder.devnotes.controllers.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.flaxcoder.devnotes.dtos.api.ForgotPasswordRequest;
import io.github.flaxcoder.devnotes.dtos.api.ResetPasswordRequest;
import io.github.flaxcoder.devnotes.services.PasswordResetService;
import jakarta.validation.Valid;

/** Recupero password, accessibile senza login (sotto /api/auth/**). */
@RestController
@RequestMapping("/api/auth/password")
public class PasswordResetRestController {

    private final PasswordResetService passwordResetService;

    public PasswordResetRestController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    /** Risponde sempre 202, che l'email sia registrata o no. */
    @PostMapping("/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgot(@Valid @RequestBody ForgotPasswordRequest body) {
        passwordResetService.requestReset(body.email());
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody ResetPasswordRequest body) {
        passwordResetService.resetPassword(body.token(), body.password());
    }
}
