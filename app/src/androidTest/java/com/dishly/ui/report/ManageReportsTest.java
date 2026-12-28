package com.dishly.ui.report;

import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.dishly.MainActivity;
import com.dishly.R;
import com.dishly.domain.model.Report;
import com.dishly.domain.model.ReportReview;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.ModerationRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.ui.common.AdminAccess;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ManageReportsTest {
    private static final class Reviews implements ModerationRepository {
        private Callback<List<ReportReview>> observer;
        String reason;
        boolean removed;
        Report.Type type = Report.Type.COMMENT;

        void emit(Report.Status status) {
            Report report = new Report("id", type == Report.Type.RECIPE ? Report.Target.TITLE : "Test comment", type,
                    Report.Reason.SPAM, status, new Date(), reason);
            observer.complete(Collections.singletonList(new ReportReview(report, "Ana",
                    "Details", "comment-c", "owner", "c", report.decided() ? new Date() : null, removed)), null);
        }

        @Override public Subscription observe(Callback<List<ReportReview>> callback) {
            observer = callback;
            emit(Report.Status.NEW);
            return () -> observer = null;
        }

        @Override public void inspect(ReportReview review, Callback<ReportReview.Content> callback) {
            callback.complete(new ReportReview.Content(true, null, "Author"), null);
        }

        @Override public void decide(ReportReview review, String rejection, boolean remove, Callback<Result> callback) {
            reason = rejection;
            removed = remove;
            emit(reason == null ? Report.Status.ACCEPTED : Report.Status.REJECTED);
            callback.complete(Result.SAVED, null);
        }
    }

    @SuppressWarnings("unchecked")
    private static AdminAccess access() {
        AuthRepository auth = (AuthRepository) Proxy.newProxyInstance(AuthRepository.class.getClassLoader(),
                new Class<?>[]{AuthRepository.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "observeSession":
                            ((Runnable) args[0]).run();
                            return (Subscription) () -> {};
                        case "checkAdmin":
                            ((Callback<Boolean>) args[1]).complete(true, null);
                            return null;
                        default: throw new AssertionError(method.getName());
                    }
                });
        return new AdminAccess(auth);
    }

    private Reviews open(ActivityScenario<MainActivity> scenario, Report.Type type) {
        Reviews reviews = new Reviews();
        reviews.type = type;
        scenario.onActivity(activity -> {
            FragmentManager manager = activity.getSupportFragmentManager();
            ManageReportsFragment fragment = new ManageReportsFragment();
            manager.beginTransaction().replace(R.id.screen_container, fragment)
                    .setMaxLifecycle(fragment, Lifecycle.State.CREATED).commitNow();
            new ViewModelProvider(fragment, new ViewModelProvider.Factory() {
                @Override public <T extends ViewModel> T create(Class<T> type) {
                    return type.cast(new ManageReportsViewModel(access(), reviews));
                }
            }).get(ManageReportsViewModel.class);
            manager.beginTransaction().setMaxLifecycle(fragment, Lifecycle.State.RESUMED).commitNow();
        });
        onView(withId(R.id.report_preview)).perform(click());
        onView(withId(R.id.review_description)).check(matches(withText("Details")));
        return reviews;
    }

    @Test public void recipeCanBeReadAndAcceptedWithoutRemoval() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Reviews data = open(scenario, Report.Type.RECIPE);
            onView(withId(R.id.review_open)).perform(scrollTo(), click());
            onView(withText("Ingredients")).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(R.string.report_close)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.review_accept)).perform(scrollTo(), click());
            onView(withText(R.string.mod_keep)).inRoot(isDialog()).perform(click());
            assertFalse(data.removed);
            onView(withText(R.string.mod_processed)).perform(click());
            onView(withText(R.string.report_accepted)).check(matches(isDisplayed()));
        }
    }

    @Test public void rejectionRequiresReasonAndMovesToProcessed() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Reviews data = open(scenario, Report.Type.COMMENT);
            onView(withId(R.id.review_reject)).perform(scrollTo(), click());
            onView(withText(R.string.mod_reject_send)).inRoot(isDialog()).perform(click());
            assertNull(data.reason);
            onView(withHint(R.string.mod_reject_hint)).inRoot(isDialog()).perform(replaceText(" Reviewed "));
            onView(withText(R.string.mod_reject_send)).inRoot(isDialog()).perform(click());
            assertEquals("Reviewed", data.reason);
            assertFalse(data.removed);
            onView(withText(R.string.mod_processed)).perform(click());
            onView(withId(R.id.report_preview)).perform(click());
            onView(withId(R.id.review_decision)).check(matches(withText("Reviewed")));
            onView(withId(R.id.review_accept)).check(matches(not(isDisplayed())));
        }
    }

    @Test public void removalRequiresExplicitSelection() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Reviews data = open(scenario, Report.Type.COMMENT);
            onView(withId(R.id.review_accept)).perform(scrollTo(), click());
            onView(withText(R.string.mod_keep)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(R.string.mod_remove_comment)).inRoot(isDialog()).perform(click());
            onView(withText(R.string.mod_accept_remove)).inRoot(isDialog()).perform(click());
            assertTrue(data.removed);
            onView(withText(R.string.mod_empty)).check(matches(isDisplayed()));
        }
    }
}
