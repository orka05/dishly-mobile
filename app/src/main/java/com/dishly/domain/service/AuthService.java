package com.dishly.domain.service;

import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Callback;

public final class AuthService {
    public enum Status {
        INCOMPLETE, UNVERIFIED, READY
    }

    public interface ProfileCallback {
        void complete(Status status, String name, Callback.Failure failure);
    }

    private final AuthRepository repository;

    public AuthService(AuthRepository repository) {
        this.repository = repository;
    }

    public void loadProfile(ProfileCallback callback) {
        String id = repository.userId();
        if (id == null) {
            callback.complete(null, null, Callback.Failure.INVALID_USER);
            return;
        }
        repository.username((name, failure) -> {
            if (!id.equals(repository.userId()))
                callback.complete(null, null, Callback.Failure.EXPIRED);
            else if (failure != null)
                callback.complete(null, null, failure);
            else
                callback.complete(status(name, repository.verified()), name, null);
        });
    }

    static Status status(String name, boolean verified) {
        if (name == null)
            return Status.INCOMPLETE;
        return verified ? Status.READY : Status.UNVERIFIED;
    }
}