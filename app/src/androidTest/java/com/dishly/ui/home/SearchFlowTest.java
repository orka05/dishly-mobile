package com.dishly.ui.home;

import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.dishly.AppDependencies;
import com.dishly.MainActivity;
import com.dishly.R;
import com.dishly.domain.repository.HomeRepository;
import com.google.firebase.auth.FirebaseAuth;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeNotNull;

// Integration tests use the signed-in debug app and its published recipe catalog.
@RunWith(AndroidJUnit4.class)
public class SearchFlowTest {
    private ActivityScenario<MainActivity> scenario;
    private HomeRepository home;

    @Before public void openSearch() {
        assumeNotNull(FirebaseAuth.getInstance().getCurrentUser());
        scenario = ActivityScenario.launch(MainActivity.class);
        awaitVisible(R.id.home_history);
        scenario.onActivity(activity -> home = AppDependencies.home(activity));
        onView(withId(R.id.search_query)).perform(click());
        awaitVisible(R.id.search_count);
        onView(withId(R.id.search_error)).check(matches(not(isDisplayed())));
    }

    private void awaitVisible(int id) {
        AtomicBoolean ready = new AtomicBoolean();
        long end = SystemClock.elapsedRealtime() + 20000;
        do {
            scenario.onActivity(activity -> {
                View view = activity.findViewById(id);
                ready.set(view != null && view.isShown() &&
                        (!(view instanceof TextView) || ((TextView) view).length() > 0));
            });
            if (ready.get()) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < end);
        fail("Timed out waiting for view " + id);
    }

    @After public void finish() {
        if (scenario != null) scenario.close();
    }

    private void tap(int id) { onView(withId(id)).perform(click()); }

    private void type(int id, String value) {
        onView(withId(id)).perform(replaceText(value), closeSoftKeyboard());
    }

    private void choose(String name) {
        type(R.id.ingredient_query, name);
        onView(org.hamcrest.Matchers.allOf(withText(name), isDescendantOfA(withId(R.id.ingredient_choices))))
                .perform(click());
    }

    @Test public void titleEmptyResultsAndNavigation() {
        type(R.id.search_query, "no-such-recipe");
        onView(withText(R.string.search_empty)).check(matches(isDisplayed()));
        tap(R.id.search_clear);
        type(R.id.search_query, "   AVOCADO    eGG ");
        onView(withId(R.id.home_name)).check(matches(withText("Avocado Egg Toast")));
        onView(withId(R.id.home_photo)).check(matches(isDisplayed()));
        tap(R.id.search_filters);
        type(R.id.search_min, "10");
        type(R.id.search_max, "9");
        onView(withId(R.id.search_apply)).check(matches(not(isEnabled())));
        type(R.id.search_max, "10");
        tap(R.id.search_apply);
        tap(R.id.home_name);
        pressBack();
        awaitVisible(R.id.search_count);
        onView(withId(R.id.search_query)).check(matches(withText("   AVOCADO    eGG ")));
        onView(withId(R.id.search_tags)).check(matches(isDisplayed()));
        onView(withId(R.id.home_name)).check(matches(withText("Avocado Egg Toast")));
        tap(R.id.search_filters);
        tap(R.id.search_reset);
        tap(R.id.search_close);
        onView(withId(R.id.search_tags)).check(matches(isDisplayed()));
        tap(R.id.search_filters);
        tap(R.id.search_reset);
        tap(R.id.search_apply);
        onView(withId(R.id.search_active)).check(matches(not(isDisplayed())));
    }

    @Test public void manualLookupLimitAndImmediatePreparation() {
        Set<String> before = home.ingredients();
        type(R.id.search_query, "Avocado Egg Toast");
        tap(R.id.search_filters);
        tap(R.id.search_manual);
        tap(R.id.search_choose);
        type(R.id.ingredient_query, "not-a-real-ingredient");
        onView(withId(R.id.ingredient_empty)).check(matches(isDisplayed()));
        choose("Bread");
        choose("Avocado");
        tap(android.R.id.button1);
        onView(withId(R.id.search_selected)).check(matches(withText("Avocado, Bread")));
        tap(R.id.search_more);
        tap(R.id.search_more);
        onView(withId(R.id.search_limit)).check(matches(withText("2")));
        onView(withId(R.id.search_apply)).check(matches(withText(containsString("(1)"))));
        tap(R.id.search_apply);
        onView(withId(R.id.search_status)).check(matches(withText(containsString("Eggs, Olive oil"))));
        tap(R.id.search_filters);
        tap(R.id.search_less);
        tap(R.id.search_apply);
        onView(withText(R.string.search_empty)).check(matches(isDisplayed()));
        tap(R.id.search_filters);
        tap(R.id.search_choose);
        choose("Eggs");
        choose("Olive oil");
        tap(android.R.id.button1);
        tap(R.id.search_less);
        onView(withId(R.id.search_less)).check(matches(not(isEnabled())));
        tap(R.id.search_apply);
        onView(withId(R.id.search_status)).check(matches(withText(R.string.search_ready)));
        assertEquals(before, home.ingredients());
    }

    @Test public void pantryEditsPersistAndCanBeCancelled() {
        Set<String> before = home.ingredients();
        try {
            type(R.id.search_query, "Avocado Egg Toast");
            tap(R.id.search_filters);
            tap(R.id.search_pantry);
            tap(R.id.search_choose);
            choose("Bread");
            tap(android.R.id.button2);
            assertEquals(before, home.ingredients());
            tap(R.id.search_choose);
            if (!before.contains("avocado")) choose("Avocado");
            if (!before.contains("bread")) choose("Bread");
            if (!before.contains("eggs")) choose("Eggs");
            if (before.contains("olive-oil")) choose("Olive oil");
            tap(android.R.id.button1);
            assertTrue(home.ingredients().contains("avocado"));
            tap(R.id.search_more);
            tap(R.id.search_apply);
            onView(withId(R.id.search_status)).check(matches(withText(containsString("Olive oil"))));
            tap(R.id.search_filters);
            tap(R.id.search_choose);
            choose("Olive oil");
            tap(android.R.id.button1);
            tap(R.id.search_apply);
            onView(withId(R.id.search_status)).check(matches(withText(R.string.search_ready)));
        } finally {
            home.setIngredients(before);
        }
    }

    private void filter(int group, int label) {
        onView(org.hamcrest.Matchers.allOf(withText(label), isDescendantOfA(withId(group))))
                .perform(scrollTo(), click());
    }

    @Test public void combinedFiltersAndAllergenExclusion() {
        type(R.id.search_query, "toast");
        tap(R.id.search_filters);
        filter(R.id.search_meal, R.string.home_breakfast);
        filter(R.id.search_dish, R.string.home_sandwich);
        filter(R.id.search_diet, R.string.home_vegetarian);
        filter(R.id.search_method, R.string.search_fry);
        filter(R.id.search_allergen, R.string.home_fish);
        onView(withId(R.id.search_apply)).check(matches(withText(containsString("(1)"))));
        filter(R.id.search_allergen, R.string.home_eggs);
        tap(R.id.search_apply);
        onView(withText(R.string.search_empty)).check(matches(isDisplayed()));
    }

    @Test public void sortAndRemoveFilter() {
        type(R.id.search_query, "avocado");
        scenario.onActivity(activity -> ((Spinner) activity.findViewById(R.id.search_sort)).setSelection(3));
        scenario.onActivity(activity -> {
            LinearLayout rows = activity.findViewById(R.id.search_results);
            assertTrue(rows.getChildCount() >= 2);
            TextView first = rows.getChildAt(0).findViewById(R.id.home_name);
            assertEquals("Avocado Egg Toast", first.getText().toString());
        });
        tap(R.id.search_filters);
        type(R.id.search_max, "9");
        tap(R.id.search_apply);
        onView(withText(R.string.search_empty)).check(matches(isDisplayed()));
        scenario.onActivity(activity -> ((LinearLayout) activity.findViewById(R.id.search_tags))
                .getChildAt(1).performClick());
        onView(withId(R.id.search_active)).check(matches(not(isDisplayed())));
        onView(withText("Avocado Egg Toast")).check(matches(isDisplayed()));
    }
}
