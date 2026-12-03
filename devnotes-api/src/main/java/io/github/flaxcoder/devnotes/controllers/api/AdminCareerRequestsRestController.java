package io.github.flaxcoder.devnotes.controllers.api;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import io.github.flaxcoder.devnotes.models.CareerRequest;
import io.github.flaxcoder.devnotes.services.CareerRequestService;

@RestController
@RequestMapping("/api/admin/career-requests")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCareerRequestsRestController {

  private final CareerRequestService careerRequestService;

  public AdminCareerRequestsRestController(CareerRequestService careerRequestService) {
    this.careerRequestService = careerRequestService;
  }

  @GetMapping("/pending")
  public List<CareerRequest> pending() {
    return careerRequestService.findPendingWithUserAndRole();
  }

  @GetMapping("/pending-count")
  public long pendingCount() {
    return careerRequestService.pendingCount();
  }

  @PostMapping("/{id}/accept")
  public void accept(@PathVariable Long id) {
    careerRequestService.accept(id);
  }

  @PostMapping("/{id}/reject")
  public void reject(@PathVariable Long id) {
    careerRequestService.reject(id);
  }
}
