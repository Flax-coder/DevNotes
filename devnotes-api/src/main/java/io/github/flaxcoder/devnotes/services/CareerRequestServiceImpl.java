package io.github.flaxcoder.devnotes.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.models.CareerRequest;
import io.github.flaxcoder.devnotes.models.Role;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.CareerRequestRepository;
import io.github.flaxcoder.devnotes.repositories.RoleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

@Service
public class CareerRequestServiceImpl implements CareerRequestService {

  private final CareerRequestRepository careerRequestRepository;
  private final RoleRepository roleRepository;
  private final UserRepository userRepository;

  public CareerRequestServiceImpl(
      CareerRequestRepository careerRequestRepository,
      RoleRepository roleRepository,
      UserRepository userRepository
  ) {
    this.careerRequestRepository = careerRequestRepository;
    this.roleRepository = roleRepository;
    this.userRepository = userRepository;
  }

  @Override
  public List<CareerRequest> findPendingWithUserAndRole() {
    return careerRequestRepository.findPendingWithUserAndRole();
  }

  @Override
  public long pendingCount() {
    return careerRequestRepository.countByIsCheckedFalse();
  }

  @Override
  @Transactional
  public void accept(Long requestId) {
    CareerRequest request = careerRequestRepository.findById(requestId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Richiesta non trovata"));
    User user = request.getUser();
    Role role = request.getRole();

    if (user == null || role == null) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Richiesta non valida (utente o ruolo mancanti).");
    }

    Role persistedRole = roleRepository.findByName(role.getName());
    if (persistedRole == null) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Ruolo non trovato: " + role.getName());
    }

    if (user.getRoles() == null) user.setRoles(new ArrayList<>());

    boolean already = user.getRoles().stream()
        .anyMatch(r -> r.getId().equals(persistedRole.getId()));

    if (!already) {
      user.getRoles().add(persistedRole);
      userRepository.save(user);
    }

    request.setIsChecked(true);
    careerRequestRepository.save(request);
  }

  @Override
  @Transactional
  public void reject(Long requestId) {
    CareerRequest request = careerRequestRepository.findById(requestId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Richiesta non trovata"));
    request.setIsChecked(true);
    careerRequestRepository.save(request);
  }

  @Override
  public CareerRequest find(Long id) {
    return careerRequestRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Richiesta non trovata"));
  }

    @Override
    @Transactional
    public void save(CareerRequest careerRequest, User user) {

        careerRequest.setUser(user);
        careerRequest.setIsChecked(false);

        careerRequestRepository.save(careerRequest);
    }
}
