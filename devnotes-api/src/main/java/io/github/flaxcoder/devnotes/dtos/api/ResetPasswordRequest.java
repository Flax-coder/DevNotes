package io.github.flaxcoder.devnotes.dtos.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Link non valido") @Size(max = 100, message = "Link non valido") String token,
        @NotBlank(message = "Scegli una password")
        @Size(min = 8, max = 100, message = "La password deve avere almeno 8 caratteri") String password) {
}
