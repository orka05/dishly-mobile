package com.dishly.ui.profile;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.AppDependencies;
import com.dishly.domain.model.Profile;
import com.dishly.domain.repository.ProfileRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.ui.common.AdminAccess;

public final class ProfileViewModel extends ViewModel {
    final AdminAccess access = new AdminAccess(AppDependencies.auth());
    private final MutableLiveData<Profile> updates = new MutableLiveData<Profile>() {
        @Override protected void onActive() { listen(); }
        @Override protected void onInactive() { stop(); }
    };
    final LiveData<Profile> profile = updates;
    final ProfileRepository repository;
    private Subscription subscription;

    public ProfileViewModel() {
        this(AppDependencies.profile());
    }

    ProfileViewModel(ProfileRepository repository) {
        this.repository = repository;
    }

    private void listen() {
        subscription = repository.observeCurrent((value, failure) -> updates.setValue(value));
    }

    private void stop() {
        if (subscription != null) subscription.remove();
        subscription = null;
    }

    void retry() {
        if (!profile.hasActiveObservers()) return;
        stop();
        listen();
    }
}