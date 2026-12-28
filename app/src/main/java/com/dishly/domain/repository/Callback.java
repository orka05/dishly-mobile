package com.dishly.domain.repository;

@FunctionalInterface
public interface Callback<T> {
    enum Failure {
        NETWORK, DENIED, LIMIT, EMAIL_TAKEN, WEAK_PASSWORD, INVALID_USER, CREDENTIALS, EXPIRED, OTHER
    }

    void complete(T value, Failure failure);
}