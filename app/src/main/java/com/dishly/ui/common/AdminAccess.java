package com.dishly.ui.common;

import androidx.lifecycle.LiveData;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Subscription;

public final class AdminAccess extends LiveData<AdminAccess.State> {
    public enum State {
        CHECKING, ALLOWED, DENIED, ERROR
    }

    private final AuthRepository repository;
    private Subscription session;
    private int generation;

    public AdminAccess(AuthRepository repository) {
        super(State.CHECKING);
        this.repository = repository;
    }

    @Override
    protected void onActive() {
        setValue(State.CHECKING);
        session = repository.observeSession(() -> check(false));
    }

    public void check(boolean refresh) {
        int request = ++generation;
        if (refresh)
            setValue(State.CHECKING);
        repository.checkAdmin(refresh, (allowed, failure) -> {
            if (request != generation)
                return;
            if (failure != null)
                setValue(State.ERROR);
            else
                setValue(allowed ? State.ALLOWED : State.DENIED);
        });
    }

    @Override
    protected void onInactive() {
        generation++;
        if (session != null)
            session.remove();
        session = null;
    }
}