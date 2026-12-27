package com.dishly.auth.data;

import android.app.Application;

import androidx.lifecycle.LiveData;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public final class AdminAccess extends LiveData<AdminAccess.State> {
    public enum State {
        CHECKING, ALLOWED, DENIED, ERROR
    }

    private final FirebaseAuth auth;
    private int generation;
    private final FirebaseAuth.IdTokenListener listener = ignored -> check(false);

    public AdminAccess(Application application) {
        super(State.CHECKING);
        auth = FirebaseApp.getApps(application).isEmpty() ? null : FirebaseAuth.getInstance();
    }

    @Override
    protected void onActive() {
        setValue(State.CHECKING);
        if (auth == null) {
            setValue(State.DENIED);
        } else {
            auth.addIdTokenListener(listener);
        }
    }

    public void check(boolean refresh) {
        int request = ++generation;
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null) {
            setValue(State.DENIED);
            return;
        }
        if (refresh)
            setValue(State.CHECKING);
        user.getIdToken(refresh).addOnCompleteListener(task -> {
            if (generation != request || auth.getCurrentUser() != user)
                return;
            if (!task.isSuccessful()) {
                setValue(State.ERROR);
            } else {
                boolean admin = Boolean.TRUE.equals(task.getResult().getClaims().get("admin"))
                        && Boolean.TRUE.equals(task.getResult().getClaims().get("email_verified"));
                setValue(admin ? State.ALLOWED : State.DENIED);
            }
        });
    }

    @Override
    protected void onInactive() {
        generation++;
        if (auth != null)
            auth.removeIdTokenListener(listener);
    }
}
