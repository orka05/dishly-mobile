package com.dishly.domain.repository;

public interface AuthRepository {
    String userId();
    String email();
    boolean verified();
    Subscription observeSession(Runnable onChange);
    void checkAdmin(boolean refresh, Callback<Boolean> callback);
    void login(String identifier, String password, Callback<Void> callback);
    void register(String name, String email, String password, Callback<Boolean> callback);
    void reserve(String name, Callback<Boolean> callback);
    void username(Callback<String> callback);
    void sendVerification(boolean serbian, Callback<Void> callback);
    void refresh(Callback<Boolean> callback);
    void resetPassword(String email, boolean serbian, Callback<Void> callback);
    void verifyPassword(String password, Callback<Void> callback);
    void changePassword(String verifiedId, String password, Callback<Void> callback);
    void logout();
}