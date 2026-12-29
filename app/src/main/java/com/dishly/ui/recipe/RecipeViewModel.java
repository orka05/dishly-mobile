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
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public final class RecipeViewModel extends AndroidViewModel {
    enum SaveState {
        IDLE, SAVING, SAVED, FAILED
    }

    private final RecipeRepository repository;
    private Subscription subscription, visibilityListener;
    final MutableLiveData<RecipeRepository.Visibility> visibility = new MutableLiveData<>();
    private final Map<String, Subscription> portraits = new HashMap<>();
    final Map<String, byte[]> avatars = new HashMap<>();
    final MutableLiveData<String> avatarChanged = new MutableLiveData<>();

    private void observeAuthors(List<RecipeComment> rows) {
        Set<String> authors = new HashSet<>();
        if (rows != null)
            for (RecipeComment row : rows)
                authors.add(row.uid);
        for (String uid : new HashSet<>(portraits.keySet())) {
            if (!authors.contains(uid))
                portraits.remove(uid).remove();
        }
        avatars.keySet().retainAll(authors);
        for (String uid : authors) {
            if (portraits.containsKey(uid))
                continue;
            portraits.put(uid, AppDependencies.reports().avatar(uid, (bytes, error) -> {
                avatars.put(uid, bytes);
                avatarChanged.setValue(uid);
            }));
        }
    }

    final MutableLiveData<RatingSummary> ratings = new MutableLiveData<>();
    final MutableLiveData<List<RecipeComment>> comments = new MutableLiveData<>();
    final MutableLiveData<SaveState> saveState = new MutableLiveData<>(SaveState.IDLE);
    final MutableLiveData<String> deletedId = new MutableLiveData<>();
    final MutableLiveData<String> error = new MutableLiveData<>();
    String editing, parent = "", mode = "", text = "";
    final List<byte[]> photos = new ArrayList<>();
    boolean newest = true;

    final HomeRecipe recipe;
    final MutableLiveData<Boolean> favorite = new MutableLiveData<>();
    private Subscription favoriteListener;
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
        if (visibilityListener != null)
            return;
        favorite.setValue(null);
        favoriteListener = home.favorites((ids, failure) -> {
            favorite.setValue(ids == null ? null : ids.contains(recipe.id));
            if (failure != null)
                error.setValue(getApplication().getString(com.dishly.R.string.favorite_error));
        });
        visibilityListener = repository.visibility((value, failure) -> {
            visibility.setValue(value);
            if (value == null || value == RecipeRepository.Visibility.REMOVED)
                stopDiscussion();
            else
                startDiscussion();
        });
    }

    private void startDiscussion() {
        if (subscription != null)
            return;
        subscription = repository.observe((summary, failure) -> {
            if (summary != null)
                ratings.setValue(summary);
        },
                (rows, failure) -> {
                    observeAuthors(rows);
                    comments.setValue(rows);
                });
    }

    void stop() {
        if (favoriteListener != null)
            favoriteListener.remove();
        favoriteListener = null;
        if (visibilityListener != null)
            visibilityListener.remove();
        visibilityListener = null;
        stopDiscussion();
    }

    private void stopDiscussion() {
        if (subscription != null)
            subscription.remove();
        subscription = null;
        for (Subscription portrait : portraits.values())
            portrait.remove();
        portraits.clear();
    }

    @Override
    protected void onCleared() {
        stop();
    }

    void setFavorite(boolean selected) {
        home.setFavorite(recipe.id, selected, (ignored, failure) -> {
            if (failure != null)
                error.setValue(getApplication().getString(com.dishly.R.string.favorite_error));
        });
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