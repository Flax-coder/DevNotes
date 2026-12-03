package io.github.flaxcoder.devnotes.dtos.api;

import jakarta.validation.constraints.NotBlank;

/** Conferma della cancellazione del proprio account. */
public record DeleteMeRequest(
        @NotBlank(message = "Inserisci la password attuale")
        String currentPassword
) {}
