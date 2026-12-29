package com.dishly.domain.repository;

import com.dishly.domain.model.Profile;

public interface ProfileRepository {
    enum Result {
        SAVED, STALE
    }

    Subscription observeCurrent(Callback<Profile> callback);

    void update(Profile original, String location, String bio, byte[] photo, boolean removePhoto,
            Callback<Result> callback);
}