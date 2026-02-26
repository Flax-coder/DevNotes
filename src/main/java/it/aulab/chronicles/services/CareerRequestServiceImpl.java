package it.aulab.chronicles.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.aulab.chronicles.models.CareerRequest;
import it.aulab.chronicles.models.Role;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.CareerRequestRepository;
import it.aulab.chronicles.repositories.RoleRepository;
import it.aulab.chronicles.repositories.UserRepository;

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
    CareerRequest request = careerRequestRepository.findById(requestId).orElseThrow();
    User user = request.getUser();
    Role role = request.getRole();

    if (user == null || role == null) {
      throw new IllegalStateException("Richiesta non valida (user/role mancanti).");
    }

    Role persistedRole = roleRepository.findByName(role.getName());
    if (persistedRole == null) {
      throw new IllegalStateException("Ruolo non trovato: " + role.getName());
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
    CareerRequest request = careerRequestRepository.findById(requestId).orElseThrow();
    request.setIsChecked(true);
    careerRequestRepository.save(request);
  }

  @Override
  public CareerRequest find(Long id) {
    return careerRequestRepository.findById(id).orElseThrow();
  }

    @Override
    @Transactional
    public void save(CareerRequest careerRequest, User user) {

        careerRequest.setUser(user);
        careerRequest.setIsChecked(false);

        careerRequestRepository.save(careerRequest);
    }
}
