package com.dishly.auth.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.R;
import com.dishly.auth.data.AccountInput;
import com.dishly.auth.data.AuthRepository;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;

public final class PasswordViewModel extends ViewModel {
    enum Step {
        EMAIL, CURRENT, NEW, SENT, CHANGED
    }

    private final AuthRepository repository = new AuthRepository();
    private final MutableLiveData<Step> step = new MutableLiveData<>();
    private FirebaseUser verifiedUser;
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
        FirebaseUser user = repository.current();
        Task<Void> request;
        switch (current) {
            case EMAIL:
                if (!AuthViewModel.validEmail(input.trim())) {
                    finish(current, R.string.auth_invalid_email);
                    return;
                }
                request = repository.resetPassword(input.trim(), serbian);
                break;
            case CURRENT:
                if (input.isEmpty() || user == null || user.getEmail() == null) {
                    finish(current, R.string.password_wrong);
                    return;
                }
                request = repository.verifyPassword(user, input);
                break;
            case NEW:
                if (verifiedUser == null || user == null || !user.getUid().equals(verifiedUser.getUid())) {
                    finish(Step.CURRENT, R.string.password_expired);
                    return;
                }
                if (!AccountInput.validPassword(input)) {
                    finish(current, R.string.auth_invalid_password);
                    return;
                }
                request = repository.changePassword(verifiedUser, input);
                break;
            default:
                return;
        }
        busy = true;
        error = 0;
        step.setValue(current);
        request.addOnCompleteListener(task -> {
            Exception failure = task.getException();
            if (current == Step.EMAIL && (task.isSuccessful() || failure instanceof FirebaseAuthInvalidUserException)) {
                finish(Step.SENT, 0);
            } else if (!task.isSuccessful()) {
                if (failure instanceof FirebaseAuthRecentLoginRequiredException) {
                    verifiedUser = null;
                    finish(Step.CURRENT, R.string.password_expired);
                } else if (failure instanceof FirebaseNetworkException)
                    finish(current, R.string.auth_network);
                else if (failure instanceof FirebaseTooManyRequestsException)
                    finish(current, R.string.auth_limit);
                else if (failure instanceof FirebaseAuthWeakPasswordException)
                    finish(current, R.string.auth_invalid_password);
                else if (current == Step.CURRENT && failure instanceof FirebaseAuthInvalidCredentialsException) {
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
        });
    }

    private void finish(Step next, int message) {
        busy = false;
        error = message;
        step.setValue(next);
    }
}