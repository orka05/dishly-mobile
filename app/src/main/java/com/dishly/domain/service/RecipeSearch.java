package com.dishly.domain.service;

import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.HomeRecipe;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToDoubleFunction;

public final class RecipeSearch {
    public enum Sort { RELEVANCE, RATING, NEWEST, TIME, NAME }
    public enum Source { OFF, MANUAL, PANTRY }
    public enum Category { MEAL, DISH, DIET, METHOD, ALLERGEN }

    public String query = "";
    public Sort sort = Sort.RELEVANCE;
    public Filters filters = new Filters();

    public static final class Filters {
        public final EnumMap<Category, Set<String>> selected = new EnumMap<>(Category.class);
        public Integer min, max;
        public boolean minHours, maxHours;
        public Source source = Source.OFF;
        public final Set<String> manual = new LinkedHashSet<>();
        public int maxMissing;

        public Filters() {
            for (Category category : Category.values()) selected.put(category, new LinkedHashSet<>());
        }

        public Filters(Filters source) {
            this();
            for (Category category : Category.values())
                selected.get(category).addAll(source.selected.get(category));
            min = source.min;
            max = source.max;
            minHours = source.minHours;
            maxHours = source.maxHours;
            this.source = source.source;
            manual.addAll(source.manual);
            maxMissing = source.maxMissing;
        }

        private long lower() { return min == null ? 0 : min * (minHours ? 60L : 1L); }
        private long upper() { return max == null ? Long.MAX_VALUE : max * (maxHours ? 60L : 1L); }

        public boolean valid() { return lower() <= upper() && maxMissing >= 0; }

        public List<String> missing(HomeRecipe recipe, Set<String> pantry) {
            if (source == Source.OFF) return Collections.emptyList();
            Set<String> available = source == Source.MANUAL ? manual : pantry;
            List<String> names = new ArrayList<>();
            recipe.ingredients.forEach((id, name) -> {
                if (!available.contains(id)) names.add(name);
            });
            return names;
        }

        private boolean matches(HomeRecipe recipe, Set<String> pantry) {
            if (recipe.minutes < lower() || recipe.minutes > upper()
                    || (source != Source.OFF && (recipe.ingredients.isEmpty()
                    || missing(recipe, pantry).size() > maxMissing))) return false;
            for (Category category : Category.values()) {
                Set<String> choices = selected.get(category);
                if (choices.isEmpty()) continue;
                List<String> labels = values(recipe, category);
                boolean disjoint = Collections.disjoint(choices, labels);
                if (category == Category.ALLERGEN) {
                    if (labels.isEmpty() || !disjoint) return false;
                } else if (disjoint) return false;
            }
            return true;
        }
    }

    public static List<String> values(HomeRecipe recipe, Category category) {
        switch (category) {
            case MEAL: return Collections.singletonList(recipe.meal);
            case DISH: return Collections.singletonList(recipe.dish);
            case DIET: return Collections.singletonList(recipe.diet);
            case METHOD: return recipe.preparations;
            case ALLERGEN: return recipe.allergens;
            default: throw new AssertionError(category);
        }
    }

    private static String normalized(String text) {
        return CatalogItem.normalize(text).toLowerCase(Locale.ROOT);
    }

    public static boolean ingredientMatches(String name, String query) {
        return normalized(name).contains(normalized(query));
    }

    // The feed supplies visible recipes in newest-first order, also used to break ties.
    public List<HomeRecipe> results(List<HomeRecipe> feed, Set<String> pantry,
                                    ToDoubleFunction<HomeRecipe> rating, Filters criteria) {
        String term = normalized(query);
        List<HomeRecipe> matches = new ArrayList<>();
        for (HomeRecipe recipe : feed)
            if (normalized(recipe.name).contains(term) && criteria.matches(recipe, pantry))
                matches.add(recipe);

        switch (sort) {
            case RELEVANCE:
                if (!term.isEmpty()) matches.sort(Comparator.comparingInt(r -> {
                    String name = normalized(r.name);
                    return name.equals(term) ? -1 : name.indexOf(term);
                }));
                break;
            case RATING: matches.sort(Comparator.comparingDouble(rating).reversed()); break;
            case TIME: matches.sort(Comparator.comparingInt(r -> r.minutes)); break;
            case NAME: matches.sort(Comparator.comparing(r -> r.name, Collator.getInstance())); break;
            case NEWEST: break;
        }
        return matches;
    }
}
