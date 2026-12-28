package com.dishly.ui.home;

import android.app.Application;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.dishly.AppDependencies;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.repository.HomeRepository;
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
    final Map<String, String> ingredients = new HashMap<>();
    Set<String> pantry;
    Set<String> planned;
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
        if (!listeners.isEmpty()) return;
        pantry = repository.ingredients();
        planned = new HashSet<>(repository.history(Section.PLAN).keySet());
        refresh();
        for (HomeRecipe recipe : recipes) {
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
        for (Subscription listener : listeners) listener.remove();
        listeners.clear();
    }

    @Override protected void onCleared() {
        stop();
    }

    boolean hasErrors() { return !failed.isEmpty(); }

    void select(Section next) {
        section = next;
        refresh();
    }

    void setIngredients(Set<String> ids) {
        repository.setIngredients(ids);
        pantry = new HashSet<>(ids);
    }

    void togglePlan(String id) {
        if (!planned.remove(id)) planned.add(id);
        repository.setPlanned(id, planned.contains(id));
        refresh();
    }

    double rating(HomeRecipe recipe) {
        RatingSummary summary = ratings.get(recipe.id);
        return section == Section.POPULAR ? summary.monthlyAverage() : summary.average();
    }

    private void refresh() {
        for (HomeRecipe recipe : recipes)
            monthly.put(recipe.id, ratings.get(recipe.id).monthlyAverage());
        rows.setValue(HomeFeed.select(section, recipes, monthly, pantry, repository.history(section),
                System.currentTimeMillis()));
    }
}
