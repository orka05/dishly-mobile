package com.dishly.ui.profile;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.R;
import com.dishly.domain.model.Profile;
import com.dishly.domain.repository.Callback.Failure;
import com.dishly.domain.repository.ProfileRepository;
import com.dishly.ui.common.PhotoCompressor;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class EditProfileViewModel extends ViewModel {
    enum State {
        READY, BUSY, SAVED
    }

    final MutableLiveData<State> state = new MutableLiveData<>(State.READY);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    Profile original;
    byte[] photo;
    boolean photoRemoved;
    int error;

    void removePhoto() {
        if (state.getValue() != State.READY)
            return;
        photo = null;
        photoRemoved = original.photo != null || !original.photoUrl.isEmpty();
        ready(0);
    }

    void selectPhoto(ContentResolver resolver, Uri uri) {
        if (uri == null || state.getValue() != State.READY)
            return;
        error = 0;
        state.setValue(State.BUSY);
        worker.execute(() -> {
            try {
                byte[] bytes = PhotoCompressor.compress(resolver, uri);
                main.post(() -> {
                    photo = bytes;
                    photoRemoved = false;
                    ready(0);
                });
            } catch (IOException | RuntimeException exception) {
                main.post(() -> ready(R.string.profile_photo_error));
            }
        });
    }

    void save(ProfileRepository repository, String location, String bio) {
        if (state.getValue() != State.READY || original == null)
            return;
        error = 0;
        state.setValue(State.BUSY);
        repository.update(original, location, bio, photo, photoRemoved, (result, failure) -> {
            if (failure == Failure.NETWORK)
                ready(R.string.auth_network);
            else if (failure == Failure.DENIED)
                ready(R.string.auth_profile_denied);
            else if (failure != null)
                ready(R.string.auth_failed);
            else if (result == ProfileRepository.Result.STALE)
                ready(R.string.profile_stale);
            else
                state.setValue(State.SAVED);
        });
    }

    private void ready(int message) {
        error = message;
        state.setValue(State.READY);
    }

    @Override
    protected void onCleared() {
        worker.shutdownNow();
    }
}