package com.dishly.ui.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.R;
import com.dishly.domain.validation.AuthValidator;
import com.dishly.AppDependencies;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.Callback.Failure;

public final class PasswordViewModel extends ViewModel {
    enum Step {
        EMAIL, CURRENT, NEW, SENT, CHANGED
    }

    private final AuthRepository repository = AppDependencies.auth();
    private final MutableLiveData<Step> step = new MutableLiveData<>();
    private String verifiedUser;
    boolean busy;
    int error;

    LiveData<Step> start(boolean reset) {
        if (step.getValue() == null)
            step.setValue(reset ? Step.EMAIL : Step.CURRENT);
        return step;
    }

    void submit(String input, boolean serbian) {
        if (busy)
            return;
        Step current = step.getValue();
        String user = repository.userId();
        switch (current) {
            case EMAIL:
                if (!AuthViewModel.validEmail(input.trim())) {
                    finish(current, R.string.auth_invalid_email);
                    return;
                }
                break;
            case CURRENT:
                if (input.isEmpty() || user == null || repository.email() == null) {
                    finish(current, R.string.password_wrong);
                    return;
                }
                break;
            case NEW:
                if (verifiedUser == null || !verifiedUser.equals(user)) {
                    finish(Step.CURRENT, R.string.password_expired);
                    return;
                }
                if (!AuthValidator.validPassword(input)) {
                    finish(current, R.string.auth_invalid_password);
                    return;
                }
                break;
            default:
                return;
        }
        busy = true;
        error = 0;
        step.setValue(current);
        Callback<Void> result = (ignored, failure) -> {
            if (current == Step.EMAIL && (failure == null || failure == Failure.INVALID_USER)) {
                finish(Step.SENT, 0);
            } else if (failure != null) {
                if (failure == Failure.EXPIRED) {
                    verifiedUser = null;
                    finish(Step.CURRENT, R.string.password_expired);
                } else if (failure == Failure.NETWORK)
                    finish(current, R.string.auth_network);
                else if (failure == Failure.LIMIT)
                    finish(current, R.string.auth_limit);
                else if (failure == Failure.WEAK_PASSWORD)
                    finish(current, R.string.auth_invalid_password);
                else if (current == Step.CURRENT && failure == Failure.CREDENTIALS) {
                    finish(current, R.string.password_wrong);
                } else
                    finish(current, R.string.auth_failed);
            } else if (current == Step.CURRENT) {
                verifiedUser = user;
                finish(Step.NEW, 0);
            } else {
                verifiedUser = null;
                finish(Step.CHANGED, 0);
            }
        };
        switch (current) {
            case EMAIL:
                repository.resetPassword(input.trim(), serbian, result);
                break;
            case CURRENT:
                repository.verifyPassword(input, result);
                break;
            case NEW:
                repository.changePassword(verifiedUser, input, result);
                break;
        }
    }

    private void finish(Step next, int message) {
        busy = false;
        error = message;
        step.setValue(next);
    }
}