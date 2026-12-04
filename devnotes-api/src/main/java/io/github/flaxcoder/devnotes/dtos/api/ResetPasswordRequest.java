package io.github.flaxcoder.devnotes.dtos.api;

import io.github.flaxcoder.devnotes.dtos.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Link non valido") @Size(max = 100, message = "Link non valido") String token,
        @NotBlank(message = "Scegli una password")
        @ValidPassword String password) {
}
