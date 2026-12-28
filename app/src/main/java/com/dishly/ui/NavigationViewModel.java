package com.dishly.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public final class NavigationViewModel extends ViewModel {
    public enum Destination { RECIPE, ACCOUNT, CATALOG, REPORTS, MODERATION }

    private final MutableLiveData<Destination> current = new MutableLiveData<>(Destination.RECIPE);

    public LiveData<Destination> destination() { return current; }

    public void openAccount() {
        if (current.getValue() == Destination.RECIPE) current.setValue(Destination.ACCOUNT);
    }

    public void openCatalog() {
        if (current.getValue() == Destination.ACCOUNT) current.setValue(Destination.CATALOG);
    }

    public void openReports() {
        if (current.getValue() == Destination.ACCOUNT) current.setValue(Destination.REPORTS);
    }

    public void openModeration() {
        if (current.getValue() == Destination.ACCOUNT) current.setValue(Destination.MODERATION);
    }

    public void back() {
        Destination from = current.getValue();
        if (from == Destination.CATALOG || from == Destination.REPORTS || from == Destination.MODERATION)
            current.setValue(Destination.ACCOUNT);
        else reset();
    }

    public void reset() {
        if (current.getValue() != Destination.RECIPE) current.setValue(Destination.RECIPE);
    }
}