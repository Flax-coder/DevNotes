package io.github.flaxcoder.devnotes.dtos.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCommentRequest(
        @NotBlank(message = "Il commento non può essere vuoto")
        @Size(max = 1000, message = "Massimo 1000 caratteri")
        String body
) {}
