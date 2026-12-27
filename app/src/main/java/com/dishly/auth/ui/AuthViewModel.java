package com.dishly.auth.ui;

import android.util.Patterns;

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
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestoreException;

public final class AuthViewModel extends ViewModel {
    public enum Screen {
        WELCOME, REGISTER, LOGIN, COMPLETE, VERIFY, RECIPE, ACCOUNT, CATALOG, RETRY
    }

    private final AuthRepository repository = new AuthRepository();
    private final MutableLiveData<Screen> state = new MutableLiveData<>();
    private boolean busy;
    private int notice;
    private String username;
    String draftName = "";
    String draftEmail = "";

    public AuthViewModel() {
        if (repository.current() == null)
            show(Screen.WELCOME, 0);
        else {
            start(Screen.RETRY);
            loadProfile();
        }
    }

    public LiveData<Screen> screen() {
        return state;
    }

    public boolean busy() {
        return busy;
    }

    public int notice() {
        return notice;
    }

    public String username() {
        return username;
    }

    public String email() {
        FirebaseUser user = repository.current();
        return user == null ? "" : user.getEmail();
    }

    private void start(Screen screen) {
        busy = true;
        notice = 0;
        state.setValue(screen);
    }

    private void show(Screen screen, int message) {
        if (screen == Screen.WELCOME || screen == Screen.RECIPE || screen == Screen.ACCOUNT || screen == Screen.VERIFY) {
            draftName = "";
            draftEmail = "";
        }
        busy = false;
        notice = message;
        state.setValue(screen);
    }

    public void open(boolean register) {
        if (!busy)
            show(register ? Screen.REGISTER : Screen.LOGIN, 0);
    }

    public void openAccount() {
        if (state.getValue() == Screen.RECIPE) show(Screen.ACCOUNT, 0);
    }

    public void openCatalog() {
        if (state.getValue() == Screen.ACCOUNT) show(Screen.CATALOG, 0);
    }

    public void back() {
        if (busy) return;
        if (state.getValue() == Screen.CATALOG) show(Screen.ACCOUNT, 0);
        else if (state.getValue() == Screen.ACCOUNT) show(Screen.RECIPE, 0);
        else if (state.getValue() == Screen.LOGIN || state.getValue() == Screen.REGISTER) show(Screen.WELCOME, 0);
    }

    public void logout() {
        if (busy)
            return;
        repository.logout();
        username = null;
        show(Screen.WELCOME, 0);
    }

    public static boolean validEmail(String email) {
        return email.length() <= 254 && Patterns.EMAIL_ADDRESS.matcher(email).matches();
    }

    public void submit(String name, String email, String password, boolean serbian) {
        if (busy)
            return;
        Screen screen = state.getValue();
        switch (screen) {
            case REGISTER:
            case COMPLETE:
                if (!AccountInput.validName(name))
                    return;
                if (screen == Screen.REGISTER && (!validEmail(email) || !AccountInput.validPassword(password)))
                    return;
                start(screen);
                Task<Boolean> reservation = screen == Screen.REGISTER
                        ? repository.register(name, email, password)
                        : repository.reserve(repository.current(), name);
                reservation.addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        fail(task.getException(), repository.current() == null ? Screen.REGISTER : Screen.RETRY);
                    } else if (!task.getResult()) {
                        show(Screen.COMPLETE, R.string.auth_name_taken);
                    } else if (repository.current().isEmailVerified()) {
                        loadProfile();
                    } else {
                        send(serbian);
                    }
                });
                break;
            case LOGIN:
                if (!validEmail(email) || password.isEmpty())
                    return;
                start(screen);
                repository.login(email, password).addOnCompleteListener(task -> {
                    if (task.isSuccessful())
                        loadProfile();
                    else
                        fail(task.getException(), Screen.LOGIN);
                });
                break;
            case VERIFY:
                start(screen);
                repository.refresh(repository.current()).addOnCompleteListener(task -> {
                    if (!task.isSuccessful())
                        fail(task.getException(), Screen.VERIFY);
                    else if (task.getResult())
                        loadProfile();
                    else
                        show(Screen.VERIFY, R.string.auth_unverified);
                });
                break;
            case RETRY:
                start(screen);
                loadProfile();
                break;
        }
    }

    private void loadProfile() {
        FirebaseUser user = repository.current();
        if (user == null) {
            show(Screen.LOGIN, R.string.auth_invalid_login);
            return;
        }
        repository.username(user).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                fail(task.getException(), Screen.RETRY);
                return;
            }
            username = task.getResult();
            if (username == null)
                show(Screen.COMPLETE, 0);
            else
                show(user.isEmailVerified() ? Screen.RECIPE : Screen.VERIFY, 0);
        });
    }

    public void resend(boolean serbian) {
        if (!busy && state.getValue() == Screen.VERIFY)
            send(serbian);
    }

    private void send(boolean serbian) {
        start(Screen.VERIFY);
        repository.sendVerification(serbian).addOnCompleteListener(task -> {
            if (task.isSuccessful())
                show(Screen.VERIFY, R.string.auth_sent);
            else
                fail(task.getException(), Screen.VERIFY);
        });
    }

    private void fail(Exception error, Screen fallback) {
        int message = R.string.auth_failed;
        if (error instanceof FirebaseNetworkException || error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error).getCode() == FirebaseFirestoreException.Code.UNAVAILABLE) {
            message = R.string.auth_network;
        } else if (error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error)
                        .getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            message = R.string.auth_profile_denied;
        } else if (error instanceof FirebaseTooManyRequestsException)
            message = R.string.auth_limit;
        else if (error instanceof FirebaseAuthUserCollisionException)
            message = R.string.auth_email_taken;
        else if (error instanceof FirebaseAuthWeakPasswordException)
            message = R.string.auth_invalid_password;
        else if (error instanceof FirebaseAuthInvalidUserException
                || error instanceof FirebaseAuthInvalidCredentialsException) {
            repository.logout();
            fallback = Screen.LOGIN;
            message = R.string.auth_invalid_login;
        }
        show(fallback, message);
    }
}