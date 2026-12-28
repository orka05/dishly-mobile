package com.dishly.domain.service;

import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.service.HomeFeed.Section;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class HomeFeedTest {
    private final long now = TimeUnit.DAYS.toMillis(100);
    private final HomeRecipe older = recipe("a", "Soup", 30, now - 20,
            Collections.singletonMap("onion", "Onion"));
    private final HomeRecipe newer = recipe("b", "Salad", 10, now - 10,
            Collections.singletonMap("lettuce", "Lettuce"));
    private final List<HomeRecipe> recipes = Arrays.asList(older, newer);
    private final Map<String, Long> history = new HashMap<>();
    private final Map<String, Double> ratings = new HashMap<>();

    private static HomeRecipe recipe(String id, String name, int minutes, long created,
                                     Map<String, String> ingredients) {
        HomeRecipe recipe = new HomeRecipe(id, name, minutes, created, 0);
        recipe.ingredients.putAll(ingredients);
        return recipe;
    }

    @Test public void monthlyRankingIgnoresUndatedOldAndFutureRatings() {
        RatingSummary summary = new RatingSummary();
        long start = HomeFeed.monthStart(now);
        summary.addDated(1, false, 0, start, now);
        summary.addDated(1, false, start - 1, start, now);
        summary.addDated(5, false, start, start, now);
        summary.addDated(3, false, now, start, now);
        summary.addDated(1, false, now + 1, start, now);
        assertEquals(4, summary.monthlyAverage(), 0.001);
    }

    private List<HomeRecipe> select(Section section) {
        return HomeFeed.select(section, recipes, ratings, Collections.singleton("onion"), history, now);
    }

    @Test public void highestMeanComesFirstAndNewestBreaksTies() {
        ratings.put("a", 4.8);
        ratings.put("b", 4.5);
        assertEquals(recipes, select(Section.POPULAR));
        assertEquals(Arrays.asList(newer, older), select(Section.NEWEST));
        ratings.put("b", 4.8);
        assertEquals(newer, select(Section.POPULAR).get(0));
        ratings.remove("b");
        assertEquals(older, select(Section.POPULAR).get(0));
    }

    @Test public void viewedExpiresAfterSevenDaysButPreparedDoesNot() {
        history.put("a", now - TimeUnit.DAYS.toMillis(7));
        history.put("b", now - TimeUnit.DAYS.toMillis(7) - 1);
        assertEquals(Collections.singletonList(older), select(Section.VIEWED));
        assertEquals(recipes, select(Section.PREPARED));
        history.put("b", now);
        assertEquals(Arrays.asList(newer, older), select(Section.VIEWED));
    }

    @Test public void ingredientIdsMustAllMatchAndUnknownIngredientsAreExcluded() {
        assertEquals(Collections.singletonList(older), select(Section.AVAILABLE));
        Map<String, String> two = new HashMap<>(older.ingredients);
        two.putAll(newer.ingredients);
        HomeRecipe both = recipe("x", "Mixed", 5, now, two);
        assertFalse(HomeFeed.canPrepare(both, older.ingredients.keySet()));
        assertTrue(HomeFeed.canPrepare(both, two.keySet()));
        assertFalse(HomeFeed.canPrepare(recipe("z", "Unknown", 5, now,
                Collections.emptyMap()), two.keySet()));
    }

    @Test public void oneMonthRespectsFebruaryInALeapYear() {
        Calendar date = Calendar.getInstance();
        date.set(2024, Calendar.MARCH, 31, 14, 30);
        long start = HomeFeed.monthStart(date.getTimeInMillis());
        date.set(2024, Calendar.FEBRUARY, 29, 14, 30);
        assertEquals(date.getTimeInMillis(), start);
    }
}
