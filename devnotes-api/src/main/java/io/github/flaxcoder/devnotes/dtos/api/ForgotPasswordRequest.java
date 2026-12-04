package io.github.flaxcoder.devnotes.dtos.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ForgotPasswordRequest(
        @NotBlank(message = "Inserisci l'email") @Email(message = "Formato email non valido") String email) {
}
