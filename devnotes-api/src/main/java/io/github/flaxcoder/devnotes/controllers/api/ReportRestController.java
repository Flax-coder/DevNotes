package io.github.flaxcoder.devnotes.controllers.api;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.CreateReportRequest;
import io.github.flaxcoder.devnotes.dtos.api.ReportGroupDto;
import io.github.flaxcoder.devnotes.dtos.api.ResolveReportRequest;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.ContentLimits;
import io.github.flaxcoder.devnotes.services.ReportService;
import jakarta.validation.Valid;

/**
 * Segnalazioni. Inviarle: chiunque abbia fatto il login (/api/reports).
 * Gestirle: moderatori e admin (/api/moderation/reports, vedi SecurityConfig).
 */
@RestController
public class ReportRestController {

    private final ReportService reportService;
    private final UserRepository userRepository;
    private final ContentLimits contentLimits;

    public ReportRestController(ReportService reportService, UserRepository userRepository, ContentLimits contentLimits) {
        this.reportService = reportService;
        this.userRepository = userRepository;
        this.contentLimits = contentLimits;
    }

    /** { alreadyReported: true } se l'utente aveva già segnalato quel contenuto (niente doppioni). */
    @PostMapping("/api/reports")
    public Map<String, Boolean> report(@Valid @RequestBody CreateReportRequest body, Principal principal) {
        User user = currentUser(principal);
        contentLimits.check(principal, ContentLimits.Action.REPORT);
        boolean created = reportService.report(user, body);
        return Map.of("alreadyReported", !created);
    }

    @GetMapping("/api/moderation/reports")
    public List<ReportGroupDto> open() {
        return reportService.openGroups();
    }

    @PostMapping("/api/moderation/reports/resolve")
    public Map<String, Boolean> resolve(@Valid @RequestBody ResolveReportRequest body, Principal principal) {
        reportService.resolve(currentUser(principal), body);
        return Map.of("ok", true);
    }

    private User currentUser(Principal principal) {
        User user = principal == null ? null : userRepository.findByEmail(principal.getName());
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }
}
