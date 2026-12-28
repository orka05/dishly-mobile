package com.dishly.ui.recipe;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.repository.HomeRepository;
import com.dishly.domain.service.HomeFeed.Section;

import com.dishly.AppDependencies;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.model.RecipeComment;
import com.dishly.domain.repository.RecipeRepository;
import com.dishly.domain.repository.Subscription;

import java.util.ArrayList;
import java.util.List;

public final class RecipeViewModel extends AndroidViewModel {
    enum SaveState {
        IDLE, SAVING, SAVED, FAILED
    }

    private final RecipeRepository repository;
    private Subscription subscription;
    final MutableLiveData<RatingSummary> ratings = new MutableLiveData<>();
    final MutableLiveData<List<RecipeComment>> comments = new MutableLiveData<>();
    final MutableLiveData<SaveState> saveState = new MutableLiveData<>(SaveState.IDLE);
    final MutableLiveData<String> deletedId = new MutableLiveData<>();
    final MutableLiveData<String> error = new MutableLiveData<>();
    String editing, parent = "", mode = "", text = "";
    final List<byte[]> photos = new ArrayList<>();
    boolean newest = true;

    final HomeRecipe recipe;
    private final HomeRepository home;

    public RecipeViewModel(Application application, SavedStateHandle state) {
        super(application);
        String id = state.get("recipeId");
        home = AppDependencies.home(application);
        recipe = home.recipes().stream().filter(row -> row.id.equals(id))
                .findFirst().orElseThrow(IllegalArgumentException::new);
        repository = AppDependencies.recipe(application, recipe.id);
        home.record(Section.VIEWED, recipe.id);
        ratings.setValue(home.initialRatings(recipe.id));
    }

    void startPreparing() {
        home.record(Section.PREPARED, recipe.id);
    }

    void start() {
        if (subscription != null)
            return;
        subscription = repository.observe((summary, failure) -> {
                    if (summary != null) ratings.setValue(summary);
                },
                (rows, failure) -> comments.setValue(rows));
    }

    void stop() {
        if (subscription != null)
            subscription.remove();
        subscription = null;
    }

    @Override
    protected void onCleared() {
        stop();
    }

    boolean favorite() {
        return repository.favorite();
    }

    void setFavorite(boolean selected) {
        repository.setFavorite(selected);
    }

    void rate(int stars) {
        repository.rate(stars, (ignored, failure) -> {
            if (failure != null)
                error.setValue("Could not save rating");
        });
    }

    void delete(String id) {
        repository.delete(id, (ignored, failure) -> {
            if (failure != null)
                error.setValue("Could not delete comment");
            else
                deletedId.setValue(id);
        });
    }

    void save(String author, String body) {
        if (saveState.getValue() == SaveState.SAVING)
            return;
        saveState.setValue(SaveState.SAVING);
        repository.save(editing, parent, author, body, new ArrayList<>(photos),
                (ignored, failure) -> saveState.setValue(failure == null ? SaveState.SAVED : SaveState.FAILED));
    }
}