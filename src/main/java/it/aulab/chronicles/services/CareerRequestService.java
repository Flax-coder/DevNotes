package it.aulab.chronicles.services;

import java.util.List;

import it.aulab.chronicles.models.CareerRequest;
import it.aulab.chronicles.models.User;

public interface CareerRequestService {

    void save(CareerRequest careerRequest, User user);

    void accept(Long requestId);

    void reject(Long requestId);

    CareerRequest find(Long id);

    List<CareerRequest> findPendingWithUserAndRole();

    long pendingCount();
}
