package com.dishly.ui.auth;

import android.util.Patterns;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.R;
import com.dishly.domain.validation.AuthValidator;
import com.dishly.AppDependencies;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.Callback.Failure;
import com.dishly.domain.service.AuthService;

public final class AuthViewModel extends ViewModel {
    public enum Screen {
        WELCOME, REGISTER, LOGIN, COMPLETE, VERIFY, SIGNED_IN, RETRY
    }

    private final AuthRepository repository = AppDependencies.auth();
    private final AuthService service = new AuthService(repository);
    private final MutableLiveData<Screen> state = new MutableLiveData<>();
    private boolean busy;
    private int notice;
    private String username;
    String draftName = "";
    String draftEmail = "";

    public AuthViewModel() {
        if (repository.userId() == null)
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

    public String userId() {
        return repository.userId();
    }

    public String username() {
        return username;
    }

    public String email() {
        String email = repository.email();
        return email == null ? "" : email;
    }

    private void start(Screen screen) {
        busy = true;
        notice = 0;
        state.setValue(screen);
    }

    private void show(Screen screen, int message) {
        if (screen == Screen.WELCOME || screen == Screen.SIGNED_IN || screen == Screen.VERIFY) {
            draftName = "";
            draftEmail = "";
        }
        busy = false;
        notice = message;
        state.setValue(screen);
    }

    public void open(boolean register) {
        if (!busy) {
            if (register && !validEmail(draftEmail.trim()))
                draftEmail = "";
            show(register ? Screen.REGISTER : Screen.LOGIN, 0);
        }
    }

    public void back() {
        if (busy)
            return;
        if (state.getValue() == Screen.LOGIN || state.getValue() == Screen.REGISTER)
            show(Screen.WELCOME, 0);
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

    static boolean validLogin(String identifier) {
        return validEmail(identifier) || AuthValidator.validName(identifier);
    }

    public void submit(String name, String email, String password, boolean serbian) {
        if (busy)
            return;
        Screen screen = state.getValue();
        switch (screen) {
            case REGISTER:
            case COMPLETE:
                if (!AuthValidator.validName(name))
                    return;
                if (screen == Screen.REGISTER && (!validEmail(email) || !AuthValidator.validPassword(password)))
                    return;
                start(screen);
                Callback<Boolean> reservation = (reserved, error) -> {
                    if (error != null) {
                        fail(error, repository.userId() == null ? Screen.REGISTER : Screen.RETRY);
                    } else if (!reserved) {
                        show(Screen.COMPLETE, R.string.auth_name_taken);
                    } else if (repository.verified()) {
                        loadProfile();
                    } else {
                        send(serbian);
                    }
                };
                if (screen == Screen.REGISTER)
                    repository.register(name, email, password, reservation);
                else
                    repository.reserve(name, reservation);
                break;
            case LOGIN:
                if (!validLogin(email) || password.isEmpty())
                    return;
                start(screen);
                repository.login(email, password, (ignored, error) -> {
                    if (error == null)
                        loadProfile();
                    else
                        fail(error, Screen.LOGIN);
                });
                break;
            case VERIFY:
                start(screen);
                repository.refresh((verified, error) -> {
                    if (error != null)
                        fail(error, Screen.VERIFY);
                    else if (verified)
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
        service.loadProfile((status, name, error) -> {
            if (error != null) {
                fail(error, Screen.RETRY);
                return;
            }
            username = name;
            switch (status) {
                case INCOMPLETE:
                    show(Screen.COMPLETE, 0);
                    break;
                case UNVERIFIED:
                    show(Screen.VERIFY, 0);
                    break;
                case READY:
                    AppDependencies.loadRecipes(() -> show(Screen.SIGNED_IN, 0),
                            () -> show(Screen.RETRY, R.string.auth_failed));
                    break;
            }
        });
    }

    public void resend(boolean serbian) {
        if (!busy && state.getValue() == Screen.VERIFY)
            send(serbian);
    }

    private void send(boolean serbian) {
        start(Screen.VERIFY);
        repository.sendVerification(serbian, (ignored, error) -> {
            if (error == null)
                show(Screen.VERIFY, R.string.auth_sent);
            else
                fail(error, Screen.VERIFY);
        });
    }

    private void fail(Failure error, Screen fallback) {
        int message = R.string.auth_failed;
        switch (error) {
            case NETWORK:
                message = R.string.auth_network;
                break;
            case DENIED:
                message = R.string.auth_profile_denied;
                break;
            case LIMIT:
                message = R.string.auth_limit;
                break;
            case EMAIL_TAKEN:
                message = R.string.auth_email_taken;
                break;
            case WEAK_PASSWORD:
                message = R.string.auth_invalid_password;
                break;
            case INVALID_USER:
            case CREDENTIALS:
                repository.logout();
                fallback = Screen.LOGIN;
                message = R.string.auth_invalid_login;
                break;
        }
        show(fallback, message);
    }
}