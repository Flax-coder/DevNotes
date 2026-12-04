package io.github.flaxcoder.devnotes.dtos.api;

import io.github.flaxcoder.devnotes.models.Report;
import jakarta.validation.constraints.NotNull;

/** action: DISMISS (ignora), HIDE (nasconde la nota), DELETE (elimina il commento). */
public record ResolveReportRequest(
        @NotNull Report.TargetType type,
        @NotNull Long targetId,
        @NotNull Action action) {

    public enum Action { DISMISS, HIDE, DELETE }
}
