package com.dishly.ui.profile;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.SavedStateHandle;

import com.dishly.AppDependencies;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.Profile;
import com.dishly.domain.repository.ProfileRepository;
import com.dishly.domain.repository.HomeRepository;
import com.dishly.domain.repository.RecipeRepository.Visibility;
import com.dishly.domain.repository.Subscription;
import com.dishly.domain.service.HomeFeed;
import com.dishly.ui.common.AdminAccess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ProfileViewModel extends ViewModel {
    final AdminAccess access = new AdminAccess(AppDependencies.auth());
    private final MutableLiveData<Profile> updates = new MutableLiveData<Profile>() {
        @Override
        protected void onActive() {
            listen();
        }

        @Override
        protected void onInactive() {
            stop();
        }
    };
    final LiveData<Profile> profile = updates;
    final ProfileRepository repository;
    private Subscription subscription;
    private final List<Subscription> recipeListeners = new ArrayList<>();
    private final Map<String, Visibility> visibility = new HashMap<>();
    final MutableLiveData<List<HomeRecipe>> recipes = new MutableLiveData<>();
    final MutableLiveData<List<HomeRecipe>> favorites = new MutableLiveData<>();
    private String author;
    final boolean visiting;
    private final String authorId;
    private HomeRepository home;
    private final List<HomeRecipe> saved = new ArrayList<>();
    private final Map<String, Subscription> savedListeners = new HashMap<>();
    boolean favoritesFailed;
    final MutableLiveData<Set<String>> favoriteIds = new MutableLiveData<>();
    final MutableLiveData<Boolean> favoriteChangeFailed = new MutableLiveData<>();

    void loadRecipes(Context context, String username) {
        if (username != null && username.equals(author))
            return;
        clearRecipes();
        if (username == null || AppDependencies.auth().userId() == null)
            return;
        author = username;
        home = AppDependencies.home(context);
        List<HomeRecipe> all = home.recipes();
        long now = System.currentTimeMillis();
        List<HomeRecipe> mine = HomeFeed.byAuthor(all, visiting ? authorId : AppDependencies.auth().userId(), username,
                now);
        if (mine.isEmpty())
            recipes.setValue(mine);
        for (HomeRecipe recipe : mine) {
            recipeListeners.add(AppDependencies.recipe(context, recipe.id).visibility((state, failure) -> {
                if (!username.equals(author))
                    return;
                visibility.put(recipe.id, state);
                publish(mine, recipes);
                if (saved.contains(recipe))
                    publish(saved, favorites);
            }));
        }
        if (visiting)
            return;
        recipeListeners.add(home.favorites((ids, failure) -> {
            if (!username.equals(author))
                return;
            favoritesFailed = failure != null;
            favoriteIds.setValue(ids);
            saved.clear();
            favorites.setValue(null);
            if (favoritesFailed)
                return;
            Map<String, Long> selected = new HashMap<>();
            for (String id : ids)
                selected.put(id, 0L);
            saved.addAll(HomeFeed.select(HomeFeed.Section.FAVORITES, all, Collections.emptyMap(),
                    Collections.emptySet(), selected, System.currentTimeMillis()));
            for (String id : new ArrayList<>(savedListeners.keySet())) {
                if (ids.contains(id))
                    continue;
                savedListeners.remove(id).remove();
                visibility.remove(id);
            }
            for (HomeRecipe recipe : saved) {
                if (mine.contains(recipe) || savedListeners.containsKey(recipe.id))
                    continue;
                savedListeners.put(recipe.id, AppDependencies.recipe(context, recipe.id).visibility((state, error) -> {
                    if (!username.equals(author) || !saved.contains(recipe))
                        return;
                    visibility.put(recipe.id, state);
                    publish(saved, favorites);
                }));
            }
            publish(saved, favorites);
        }));
    }

    void setFavorite(HomeRecipe recipe, boolean selected) {
        Set<String> ids = favoriteIds.getValue();
        if (visiting || home == null || ids == null || ids.contains(recipe.id) == selected)
            return;
        home.setFavorite(recipe.id, selected, (ignored, failure) -> {
            if (failure != null)
                favoriteChangeFailed.setValue(true);
        });
    }

    private void publish(List<HomeRecipe> source, MutableLiveData<List<HomeRecipe>> target) {
        List<HomeRecipe> visible = new ArrayList<>();
        for (HomeRecipe candidate : source) {
            if (!visibility.containsKey(candidate.id))
                return;
            Visibility status = visibility.get(candidate.id);
            if (status == null) {
                target.setValue(null);
                return;
            }
            if (status != Visibility.REMOVED)
                visible.add(candidate);
        }
        target.setValue(visible);
    }

    boolean showCover(HomeRecipe recipe) {
        return visibility.get(recipe.id) == Visibility.VISIBLE;
    }

    boolean recipeError() {
        return visibility.containsValue(null);
    }

    private void clearRecipes() {
        author = null;
        favoritesFailed = false;
        favoriteIds.setValue(null);
        for (Subscription listener : savedListeners.values())
            listener.remove();
        savedListeners.clear();
        saved.clear();
        home = null;
        for (Subscription listener : recipeListeners)
            listener.remove();
        recipeListeners.clear();
        visibility.clear();
        recipes.setValue(null);
        favorites.setValue(null);
    }

    public ProfileViewModel(SavedStateHandle state) {
        String name = state.get("authorName");
        authorId = state.get("authorId");
        visiting = name != null;
        repository = visiting ? AppDependencies.authorProfile(authorId, name) : AppDependencies.profile();
    }

    ProfileViewModel(ProfileRepository repository) {
        visiting = false;
        authorId = null;
        this.repository = repository;
    }

    private void listen() {
        subscription = repository.observeCurrent((value, failure) -> updates.setValue(value));
    }

    private void stop() {
        clearRecipes();
        if (subscription != null)
            subscription.remove();
        subscription = null;
    }

    void retry() {
        if (!profile.hasActiveObservers())
            return;
        stop();
        listen();
    }
}