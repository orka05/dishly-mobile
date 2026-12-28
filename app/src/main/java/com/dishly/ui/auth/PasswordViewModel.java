package com.dishly.ui.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.R;
import com.dishly.domain.validation.AuthValidator;
import com.dishly.AppDependencies;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Callback.Failure;

public final class PasswordViewModel extends ViewModel {
    enum Step {
        INPUT, SENT, CHANGED
    }

    private final AuthRepository repository = AppDependencies.auth();
    private final MutableLiveData<Step> step = new MutableLiveData<>(Step.INPUT);
    boolean busy;
    int error;

    LiveData<Step> step() {
        return step;
    }

    private void start() {
        busy = true;
        error = 0;
        step.setValue(Step.INPUT);
    }

    void reset(String email, boolean serbian) {
        if (busy) return;
        if (!AuthViewModel.validEmail(email.trim())) {
            finish(Step.INPUT, R.string.auth_invalid_email);
            return;
        }
        start();
        repository.resetPassword(email.trim(), serbian, (ignored, failure) -> {
            if (failure == null || failure == Failure.INVALID_USER) finish(Step.SENT, 0);
            else fail(failure);
        });
    }

    void change(String current, String next, String confirm) {
        if (busy) return;
        String uid = repository.userId();
        if (current.isEmpty()) finish(Step.INPUT, R.string.password_enter_current);
        else if (!AuthValidator.validPassword(next)) finish(Step.INPUT, R.string.auth_invalid_password);
        else if (!next.equals(confirm)) finish(Step.INPUT, R.string.password_mismatch);
        else if (next.equals(current)) finish(Step.INPUT, R.string.password_same);
        else if (uid == null) finish(Step.INPUT, R.string.password_expired);
        else {
            start();
            repository.verifyPassword(current, (ignored, failure) -> {
                if (failure != null) {
                    fail(failure);
                    return;
                }
                repository.changePassword(uid, next, (result, problem) -> {
                    if (problem == null) finish(Step.CHANGED, 0);
                    else fail(problem);
                });
            });
        }
    }

    private void fail(Failure failure) {
        switch (failure) {
            case NETWORK: finish(Step.INPUT, R.string.auth_network); break;
            case LIMIT: finish(Step.INPUT, R.string.auth_limit); break;
            case WEAK_PASSWORD: finish(Step.INPUT, R.string.auth_invalid_password); break;
            case CREDENTIALS: finish(Step.INPUT, R.string.password_wrong); break;
            case EXPIRED: finish(Step.INPUT, R.string.password_expired); break;
            default: finish(Step.INPUT, R.string.auth_failed);
        }
    }

    private void finish(Step next, int message) {
        busy = false;
        error = message;
        step.setValue(next);
    }
}