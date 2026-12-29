package com.dishly.domain.service;

import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.service.RecipeSearch.Category;
import com.dishly.domain.service.RecipeSearch.Filters;
import com.dishly.domain.service.RecipeSearch.Sort;
import com.dishly.domain.service.RecipeSearch.Source;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class RecipeSearchTest {
    private final RecipeSearch search = new RecipeSearch();
    private final Filters f = search.filters;
    private final HomeRecipe soup = make("Tomato Soup", 60, "Lunch", "Soup", "Vegan", "Boil");
    private final HomeRecipe toast = make("Egg Toast", 10, "Breakfast", "Sandwich", "Vegetarian", "Fry");
    private final HomeRecipe pasta = make("Creamy Tomato Pasta", 30, "Dinner", "Pasta", "Vegetarian", "Boil");
    private final List<HomeRecipe> feed = Arrays.asList(pasta, soup, toast);
    private final Set<String> pantry = Collections.singleton("egg");

    public RecipeSearchTest() {
        soup.ingredients.put("tomato", "Tomato");
        soup.ingredients.put("oil", "Oil");
        toast.ingredients.put("egg", "Egg");
        toast.ingredients.put("bread", "Bread");
        toast.allergens.addAll(Arrays.asList("Eggs", "Gluten"));
        pasta.ingredients.put("pasta", "Pasta");
        pasta.ingredients.put("tomato", "Tomato");
        pasta.ingredients.put("cream", "Cream");
        pasta.allergens.addAll(Arrays.asList("Milk", "Gluten"));
        pasta.preparations.add("Fry");
    }

    private static HomeRecipe make(String name, int time, String meal, String dish, String diet, String method) {
        HomeRecipe recipe = new HomeRecipe(name, name, time, 0, 0);
        recipe.meal = meal;
        recipe.dish = dish;
        recipe.diet = diet;
        recipe.preparations.add(method);
        return recipe;
    }

    private List<HomeRecipe> results() {
        return search.results(feed, pantry, r -> r == soup ? 5 : r == pasta ? 4 : 0, f);
    }

    @Test public void titleIsASubstringIgnoringCaseAndWhitespace() {
        search.query = "  ";
        assertEquals(feed, results());
        search.query = "  mY   ToMA  ";
        assertEquals(List.of(pasta), results());
        search.query = "eggplant";
        assertTrue(results().isEmpty());
    }

    @Test public void rankingAndSortingOnlyReorderMatches() {
        search.query = "tomato";
        assertEquals(List.of(soup, pasta), results());
        search.sort = Sort.NEWEST;
        assertEquals(List.of(pasta, soup), results());
        search.query = "";
        search.sort = Sort.TIME;
        assertEquals(List.of(toast, pasta, soup), results());
        search.sort = Sort.NAME;
        assertEquals(List.of(pasta, toast, soup), results());
        search.sort = Sort.RATING;
        assertEquals(List.of(soup, pasta, toast), results());
        assertEquals(List.of(pasta, soup, toast), feed);
    }

    @Test public void oneSidedAndMixedTimeBoundsAreInclusive() {
        f.min = 30;
        assertEquals(List.of(pasta, soup), results());
        f.maxHours = true;
        f.max = 1;
        assertEquals(List.of(pasta, soup), results());
        f.minHours = true;
        f.min = 1;
        assertEquals(List.of(soup), results());
        f.maxHours = false;
        f.max = 59;
        assertFalse(f.valid());
        assertTrue(results().isEmpty());
        f.min = null;
        assertTrue(f.valid());
        assertEquals(List.of(pasta, toast), results());
    }

    @Test public void multiChoiceWithinOneCategoryAndIntersectionAcrossCategories() {
        f.selected.get(Category.MEAL).addAll(List.of("Breakfast", "Dinner"));
        f.selected.get(Category.METHOD).add("Fry");
        f.selected.get(Category.DIET).add("Vegetarian");
        assertEquals(List.of(pasta, toast), results());
        f.selected.get(Category.DISH).add("Sandwich");
        assertEquals(List.of(toast), results());
        f.selected.get(Category.METHOD).clear();
        f.selected.get(Category.METHOD).add("Boil");
        assertTrue(results().isEmpty());
    }

    @Test public void excludeAnySelectedAllergenAndUnknownDeclarations() {
        f.selected.get(Category.ALLERGEN).add("Milk");
        assertEquals(List.of(toast), results());
        f.selected.get(Category.ALLERGEN).add("Eggs");
        assertTrue(results().isEmpty());
    }

    @Test public void manualIngredientLookupAcceptsOnlyNameMatches() {
        assertTrue(RecipeSearch.ingredientMatches("Olive oil", "  VE   Oi "));
        assertTrue(RecipeSearch.ingredientMatches("Egg", ""));
        assertFalse(RecipeSearch.ingredientMatches("Egg", "Pasta"));
    }

    @Test public void manualAndSavedSelectionsAreIndependent() {
        f.source = Source.MANUAL;
        f.manual.addAll(List.of("oil", "tomato", "unrelated"));
        assertEquals(List.of(soup), results());
        assertTrue(f.missing(soup, pantry).isEmpty());
        assertEquals(List.of("Egg", "Bread"), f.missing(toast, pantry));
        f.source = Source.PANTRY;
        assertTrue(results().isEmpty());
        f.maxMissing = 1;
        assertEquals(List.of(toast), results());
        assertEquals(List.of("Bread"), f.missing(toast, pantry));
        f.maxMissing = 2;
        assertEquals(List.of(soup, toast), results());
        f.source = Source.OFF;
        assertEquals(feed, results());
    }

    @Test public void emptyInventoryAndRecipesWithoutIngredients() {
        f.source = Source.MANUAL;
        assertTrue(results().isEmpty());
        f.maxMissing = 2;
        soup.ingredients.clear();
        assertEquals(List.of(toast), results());
        f.maxMissing = -1;
        assertFalse(f.valid());
    }

    @Test public void missingLimitCombinesWithTimeTitleAndAllergens() {
        search.query = "tomato";
        f.source = Source.MANUAL;
        f.manual.add("tomato");
        f.maxMissing = 2;
        f.max = 30;
        f.selected.get(Category.ALLERGEN).add("Eggs");
        assertEquals(List.of(pasta), results());
        f.maxMissing = 1;
        assertTrue(results().isEmpty());
    }

    @Test public void cancelledDraftDoesNotAffectAppliedFilters() {
        f.source = Source.MANUAL;
        f.manual.add("egg");
        f.maxMissing = 1;
        f.selected.get(Category.DISH).add("Sandwich");
        Filters draft = new Filters(f);
        assertEquals(f.manual, draft.manual);
        assertEquals(f.maxMissing, draft.maxMissing);
        draft.manual.clear();
        draft.selected.get(Category.DISH).clear();
        draft.maxMissing = 0;
        assertEquals(List.of(toast), results());
        assertEquals(Set.of("Sandwich"), f.selected.get(Category.DISH));
    }
}
