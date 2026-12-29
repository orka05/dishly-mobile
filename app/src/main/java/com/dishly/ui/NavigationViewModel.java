package com.dishly.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.dishly.domain.service.HomeFeed.Section;
import com.dishly.domain.service.RecipeSearch;

public final class NavigationViewModel extends ViewModel {
    public enum Destination {
        HOME, SEARCH, RECIPE, ACCOUNT, AUTHOR, CATALOG, REPORTS, MODERATION, REQUESTS, REVIEW
    }

    private final MutableLiveData<Destination> current = new MutableLiveData<>(Destination.HOME);
    private Destination beforeAccount = Destination.HOME;
    public Section homeSection = Section.POPULAR;
    public int homeScroll;
    public boolean showPantry;
    public boolean profileFavorites;
    private Destination beforeRecipe = Destination.HOME;
    public String recipeId;
    public String authorId;
    public String authorName;
    private String sourceRecipe;
    private Destination beforeAuthorRecipe;
    public RecipeSearch search = new RecipeSearch();
    public int searchScroll;
    public boolean showFilters;
    public boolean focusSearch;

    public void openHome(Section section, boolean pantry) {
        homeSection = section;
        homeScroll = 0;
        showPantry = pantry;
        current.setValue(Destination.HOME);
    }

    public void openSearch(boolean filters) {
        search = new RecipeSearch();
        searchScroll = 0;
        showFilters = filters;
        focusSearch = !filters;
        current.setValue(Destination.SEARCH);
    }

    public LiveData<Destination> destination() {
        return current;
    }

    public void openRecipe(String id) {
        if (current.getValue() != Destination.HOME && current.getValue() != Destination.SEARCH
                && current.getValue() != Destination.ACCOUNT && current.getValue() != Destination.AUTHOR)
            return;
        if (current.getValue() == Destination.ACCOUNT && beforeAccount == Destination.RECIPE)
            beforeAccount = Destination.HOME;
        beforeRecipe = current.getValue();
        recipeId = id;
        current.setValue(Destination.RECIPE);
    }

    public void openAuthor(String uid, String name) {
        if (current.getValue() != Destination.RECIPE)
            return;
        if (beforeRecipe == Destination.AUTHOR) {
            back();
            return;
        }
        sourceRecipe = recipeId;
        beforeAuthorRecipe = beforeRecipe;
        authorId = uid;
        authorName = name;
        current.setValue(Destination.AUTHOR);
    }

    public void openAccount() {
        if (current.getValue() == Destination.AUTHOR) {
            profileFavorites = false;
            beforeAccount = Destination.HOME;
            current.setValue(Destination.ACCOUNT);
            return;
        }
        if (current.getValue() == Destination.HOME || current.getValue() == Destination.RECIPE) {
            profileFavorites = false;
            if (current.getValue() != Destination.RECIPE || beforeRecipe != Destination.ACCOUNT)
                beforeAccount = current.getValue();
            current.setValue(Destination.ACCOUNT);
        }
    }

    public void openCatalog() {
        if (current.getValue() == Destination.ACCOUNT)
            current.setValue(Destination.CATALOG);
    }

    public void openReports() {
        if (current.getValue() == Destination.ACCOUNT)
            current.setValue(Destination.REPORTS);
    }

    public void openModeration() {
        if (current.getValue() == Destination.ACCOUNT)
            current.setValue(Destination.MODERATION);
    }

    public void openRequests(boolean review) {
        current.setValue(review ? Destination.REVIEW : Destination.REQUESTS);
    }

    public void back() {
        Destination from = current.getValue();
        if (from == Destination.AUTHOR) {
            recipeId = sourceRecipe;
            beforeRecipe = beforeAuthorRecipe;
            current.setValue(Destination.RECIPE);
        } else if (from == Destination.REVIEW)
            current.setValue(Destination.CATALOG);
        else if (from == Destination.CATALOG || from == Destination.REPORTS
                || from == Destination.MODERATION || from == Destination.REQUESTS)
            current.setValue(Destination.ACCOUNT);
        else if (current.getValue() == Destination.ACCOUNT)
            current.setValue(beforeAccount);
        else if (from == Destination.RECIPE)
            current.setValue(beforeRecipe);
        else
            current.setValue(Destination.HOME);
    }

    public void reset() {
        recipeId = null;
        authorId = null;
        authorName = null;
        sourceRecipe = null;
        search = new RecipeSearch();
        beforeRecipe = Destination.HOME;
        homeSection = Section.POPULAR;
        showPantry = false;
        profileFavorites = false;
        homeScroll = 0;
        beforeAccount = Destination.HOME;
        if (current.getValue() != Destination.HOME)
            current.setValue(Destination.HOME);
    }
}
