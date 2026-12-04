package io.github.flaxcoder.devnotes.dtos.api;

import io.github.flaxcoder.devnotes.models.Report;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReportRequest(
        @NotNull(message = "Cosa vuoi segnalare?") Report.TargetType type,
        @NotNull(message = "Cosa vuoi segnalare?") Long targetId,
        @NotNull(message = "Scegli un motivo") Report.Reason reason,
        @Size(max = 500, message = "Massimo 500 caratteri") String note) {
}
