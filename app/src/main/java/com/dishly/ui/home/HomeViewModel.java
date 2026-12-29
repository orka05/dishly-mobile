package com.dishly.ui.home;

import android.app.Application;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.dishly.AppDependencies;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.repository.HomeRepository;
import com.dishly.domain.repository.RecipeRepository.Visibility;
import com.dishly.domain.repository.Subscription;
import com.dishly.domain.service.HomeFeed;
import com.dishly.domain.service.HomeFeed.Section;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class HomeViewModel extends AndroidViewModel {
    final MutableLiveData<List<HomeRecipe>> rows = new MutableLiveData<>();
    private final List<Subscription> listeners = new ArrayList<>();
    private final Set<String> failed = new HashSet<>();
    private final Map<String, RatingSummary> ratings = new HashMap<>();
    private final Map<String, Double> monthly = new HashMap<>();
    private final HomeRepository repository;
    private final List<HomeRecipe> recipes;
    private final Map<String, Visibility> visibility = new HashMap<>();

    boolean showCover(HomeRecipe recipe) {
        return visibility.get(recipe.id) == Visibility.VISIBLE;
    }

    final Map<String, String> ingredients = new HashMap<>();

    List<HomeRecipe> recipes() {
        return recipes;
    }

    boolean loaded() {
        return visibility.size() == recipes.size();
    }

    Set<String> pantry = new HashSet<>();
    final Set<String> favorites = new HashSet<>();
    boolean favoritesReady;
    final MutableLiveData<Integer> favoriteNotice = new MutableLiveData<>();
    Section section = Section.POPULAR;

    public HomeViewModel(Application application) {
        super(application);
        repository = AppDependencies.home(application);
        recipes = repository.recipes();
        for (HomeRecipe recipe : recipes) {
            ratings.put(recipe.id, repository.initialRatings(recipe.id));
            ingredients.putAll(recipe.ingredients);
        }
    }

    void start() {
        if (!listeners.isEmpty())
            return;
        pantry = repository.ingredients();
        listeners.add(repository.observePantry((ignored, error) -> {
            if (error != null)
                failed.add("pantry");
            else
                failed.remove("pantry");
            pantry = repository.ingredients();
            refresh();
        }));
        favorites.clear();
        favoritesReady = false;
        listeners.add(repository.favorites((ids, failure) -> {
            favorites.clear();
            favoritesReady = failure == null;
            if (favoritesReady) {
                failed.remove("favorites");
                favorites.addAll(ids);
            } else
                failed.add("favorites");
            refresh();
        }));
        refresh();
        for (HomeRecipe recipe : recipes) {
            listeners.add(AppDependencies.recipe(getApplication(), recipe.id).visibility((value, error) -> {
                visibility.put(recipe.id, value);
                if (error != null)
                    failed.add("visibility-" + recipe.id);
                else
                    failed.remove("visibility-" + recipe.id);
                refresh();
            }));
            listeners.add(repository.ratings(recipe.id, (result, error) -> {
                if (error != null) {
                    failed.add(recipe.id);
                } else {
                    failed.remove(recipe.id);
                    ratings.put(recipe.id, result);
                }
                refresh();
            }));
        }
    }

    void stop() {
        for (Subscription listener : listeners)
            listener.remove();
        listeners.clear();
    }

    @Override
    protected void onCleared() {
        stop();
    }

    boolean hasErrors() {
        for (String key : failed)
            if (visibility.get(key) != Visibility.REMOVED)
                return true;
        return false;
    }

    void select(Section next) {
        section = next;
        refresh();
    }

    void setIngredients(Set<String> ids) {
        repository.setIngredients(ids);
        pantry = new HashSet<>(ids);
    }

    void toggleFavorite(String id) {
        if (!favoritesReady)
            return;
        boolean selected = !favorites.contains(id);
        repository.setFavorite(id, selected, (ignored, failure) -> favoriteNotice.setValue(
                failure != null ? com.dishly.R.string.favorite_error
                        : selected
                                ? com.dishly.R.string.favorite_saved
                                : com.dishly.R.string.favorite_removed));
    }

    double rating(HomeRecipe recipe) {
        RatingSummary summary = ratings.get(recipe.id);
        return section == Section.POPULAR ? summary.monthlyAverage() : summary.average();
    }

    private void refresh() {
        for (HomeRecipe recipe : recipes)
            monthly.put(recipe.id, ratings.get(recipe.id).monthlyAverage());
        List<HomeRecipe> visible = new ArrayList<>();
        for (HomeRecipe recipe : recipes) {
            Visibility state = visibility.get(recipe.id);
            if (state != null && state != Visibility.REMOVED)
                visible.add(recipe);
        }
        rows.setValue(HomeFeed.select(section, visible, monthly, pantry, repository.history(section),
                System.currentTimeMillis()));
    }
}
