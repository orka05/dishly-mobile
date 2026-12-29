package com.dishly.ui.profile;

import android.graphics.Bitmap;

import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.dishly.MainActivity;
import com.dishly.R;
import com.dishly.domain.model.Profile;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.ProfileRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.ui.NavigationViewModel;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.isClickable;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isSelected;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;

@RunWith(AndroidJUnit4.class)
public class ProfileFragmentTest {
    @Test
    public void visitorHasNoOwnerActionsAndBackRestoresRecipe() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                NavigationViewModel navigation = new NavigationViewModel();
                navigation.openRecipe("first");
                navigation.openAuthor(null, "petar");
                navigation.openRecipe("second");
                navigation.back();
                org.junit.Assert.assertEquals(NavigationViewModel.Destination.AUTHOR,
                        navigation.destination().getValue());
                android.os.Bundle args = new android.os.Bundle();
                args.putString("authorName", navigation.authorName);
                activity.getSupportFragmentManager().beginTransaction()
                        .replace(R.id.screen_container, ProfileFragment.class, args).commitNow();
                navigation.back();
                org.junit.Assert.assertEquals("first", navigation.recipeId);
            });
            onView(withId(R.id.profile_author_recipes)).check(matches(isDisplayed()));
            for (int control : new int[] { R.id.profile_edit, R.id.profile_logout, R.id.profile_options,
                    R.id.my_requests, R.id.my_reports, R.id.profile_tabs }) {
                onView(allOf(withId(control), isDisplayed())).check(doesNotExist());
            }
            onView(withId(R.id.profile_author_recipes)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void profileShowsDataAndSwitchesTabs() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                FragmentManager manager = activity.getSupportFragmentManager();
                ProfileFragment fragment = new ProfileFragment();
                manager.beginTransaction().replace(R.id.screen_container, fragment)
                        .setMaxLifecycle(fragment, Lifecycle.State.CREATED).commitNow();
                new ViewModelProvider(fragment, new ViewModelProvider.Factory() {
                    @Override
                    public <T extends ViewModel> T create(Class<T> type) {
                        return type.cast(new ProfileViewModel(new ProfileRepository() {
                            private Callback<Profile> observer;

                            @Override
                            public Subscription observeCurrent(Callback<Profile> callback) {
                                observer = callback;
                                ByteArrayOutputStream image = new ByteArrayOutputStream();
                                Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
                                        .compress(Bitmap.CompressFormat.PNG, 100, image);
                                callback.complete(new Profile("boban_petrovic", "Novi Sad", "Home cook", null, 0,
                                        image.toByteArray()), null);
                                return () -> observer = null;
                            }

                            @Override
                            public void update(Profile original, String location, String bio,
                                    byte[] photo, boolean removePhoto, Callback<Result> callback) {
                                byte[] updated = removePhoto ? null : (photo == null ? original.photo : photo);
                                observer.complete(new Profile(original.username, location, bio, null,
                                        original.recipeCount, updated), null);
                                callback.complete(Result.SAVED, null);
                            }
                        }));
                    }
                }).get(ProfileViewModel.class);
                manager.beginTransaction().setMaxLifecycle(fragment, Lifecycle.State.RESUMED).commitNow();
            });
            onView(withId(R.id.profile_username)).check(matches(withText("boban_petrovic")));
            onView(allOf(withText(R.string.home_account), isDescendantOfA(withId(R.id.home_navigation))))
                    .check(matches(allOf(isDisplayed(), isDescendantOfA(isSelected()))));
            onView(withId(R.id.profile_initial)).check(matches(withText("B")));
            onView(withId(R.id.profile_location)).check(matches(withText("Novi Sad")));
            onView(withId(R.id.profile_bio)).check(matches(withText("Home cook")));
            String count = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .getTargetContext().getResources().getQuantityString(R.plurals.profile_recipe_count, 0, 0);
            onView(withId(R.id.profile_recipe_count)).check(matches(withText(count)));
            onView(withId(R.id.profile_edit)).perform(click());
            onView(withId(R.id.edit_username)).check(matches(withText("boban_petrovic")));
            onView(withId(R.id.remove_photo)).perform(click());
            onView(withId(R.id.remove_photo)).check(matches(not(isDisplayed())));
            onView(withId(R.id.dialog_cancel)).perform(scrollTo(), click());
            onView(withId(R.id.profile_edit)).perform(click());
            onView(withId(R.id.remove_photo)).perform(click());
            onView(withId(R.id.edit_location)).perform(replaceText("Beograd"));
            onView(withId(R.id.change_password)).perform(scrollTo(), click());
            onView(withId(R.id.dialog_cancel)).perform(click());
            onView(withId(R.id.edit_location)).check(matches(withText("Beograd")));
            onView(withId(R.id.edit_username)).check(matches(not(isClickable())));
            onView(withId(R.id.dialog_submit)).perform(scrollTo(), click());
            onView(withId(R.id.profile_username)).check(matches(withText("boban_petrovic")));
            onView(withId(R.id.profile_location)).check(matches(withText("Beograd")));
            onView(withId(R.id.profile_edit)).perform(click());
            onView(withId(R.id.remove_photo)).check(matches(not(isDisplayed())));
            onView(withId(R.id.dialog_cancel)).perform(scrollTo(), click());
            onView(withId(R.id.profile_new_recipe)).check(matches(isDisplayed())).check(matches(not(isClickable())));
            onView(allOf(withText(R.string.profile_favorites), isDescendantOfA(withId(R.id.profile_tabs))))
                    .perform(click());
            onView(withId(R.id.profile_new_recipe)).check(doesNotExist());
            onView(withText(R.string.profile_mine)).perform(click());
            onView(withId(R.id.profile_new_recipe)).check(matches(isDisplayed()));
            onView(withId(R.id.home_navigation)).check(matches(isDisplayed()));
        }
    }
}