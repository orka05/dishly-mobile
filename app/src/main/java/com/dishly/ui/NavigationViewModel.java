package com.dishly.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.domain.service.HomeFeed.Section;
import com.dishly.domain.service.RecipeSearch;

public final class NavigationViewModel extends ViewModel {
    public enum Destination { HOME, SEARCH, RECIPE, ACCOUNT, CATALOG, REPORTS, MODERATION, REQUESTS, REVIEW }

    private final MutableLiveData<Destination> current = new MutableLiveData<>(Destination.HOME);
    private Destination beforeAccount = Destination.HOME;
    public Section homeSection = Section.POPULAR;
    public int homeScroll;
    private Destination beforeRecipe = Destination.HOME;
    public String recipeId;
    public RecipeSearch search = new RecipeSearch();
    public int searchScroll;
    public boolean showFilters;
    public boolean focusSearch;

    public void openSearch(boolean filters) {
        search = new RecipeSearch();
        searchScroll = 0;
        showFilters = filters;
        focusSearch = !filters;
        current.setValue(Destination.SEARCH);
    }

    public LiveData<Destination> destination() { return current; }

    public void openRecipe(String id) {
        if (current.getValue() != Destination.HOME && current.getValue() != Destination.SEARCH) return;
        beforeRecipe = current.getValue();
        recipeId = id;
        current.setValue(Destination.RECIPE);
    }

    public void openAccount() {
        if (current.getValue() == Destination.HOME || current.getValue() == Destination.RECIPE) {
            beforeAccount = current.getValue();
            current.setValue(Destination.ACCOUNT);
        }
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

    public void openRequests(boolean review) {
        current.setValue(review ? Destination.REVIEW : Destination.REQUESTS);
    }

    public void back() {
        Destination from = current.getValue();
        if (from == Destination.REVIEW)
            current.setValue(Destination.CATALOG);
        else if (from == Destination.CATALOG || from == Destination.REPORTS
                || from == Destination.MODERATION || from == Destination.REQUESTS)
            current.setValue(Destination.ACCOUNT);
        else if (current.getValue() == Destination.ACCOUNT) current.setValue(beforeAccount);
        else if (from == Destination.RECIPE) current.setValue(beforeRecipe);
        else current.setValue(Destination.HOME);
    }

    public void reset() {
        recipeId = null;
        search = new RecipeSearch();
        beforeRecipe = Destination.HOME;
        homeSection = Section.POPULAR;
        homeScroll = 0;
        beforeAccount = Destination.HOME;
        if (current.getValue() != Destination.HOME) current.setValue(Destination.HOME);
    }
}
