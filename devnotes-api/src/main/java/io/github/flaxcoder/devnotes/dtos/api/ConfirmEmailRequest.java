package io.github.flaxcoder.devnotes.dtos.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmEmailRequest(
        @NotBlank(message = "Link non valido") @Size(max = 100, message = "Link non valido") String token) {
}
