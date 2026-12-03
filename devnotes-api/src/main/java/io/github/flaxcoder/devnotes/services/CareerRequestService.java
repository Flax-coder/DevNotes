package io.github.flaxcoder.devnotes.services;

import java.util.List;

import io.github.flaxcoder.devnotes.models.CareerRequest;
import io.github.flaxcoder.devnotes.models.User;

public interface CareerRequestService {

    void save(CareerRequest careerRequest, User user);

    void accept(Long requestId);

    void reject(Long requestId);

    CareerRequest find(Long id);

    List<CareerRequest> findPendingWithUserAndRole();

    long pendingCount();
}
