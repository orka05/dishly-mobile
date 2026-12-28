package com.dishly.ui.report;

import android.widget.Spinner;
import com.google.android.material.button.MaterialButton;
import static org.junit.Assert.assertEquals;
import androidx.test.core.app.ActivityScenario;
import androidx.lifecycle.ViewModelProvider;
import java.util.Collections;
import static androidx.test.espresso.action.ViewActions.click;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.dishly.MainActivity;
import com.dishly.R;
import com.dishly.domain.model.Report;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.not;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;

@RunWith(AndroidJUnit4.class)
public class ReportSheetTest {
    @Test public void listOnlyOffersWithdrawalWhilePending() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                activity.getSupportFragmentManager().beginTransaction()
                        .replace(R.id.screen_container, new MyReportsFragment()).commitNow();
                new ViewModelProvider(activity).get(MyReportsViewModel.class).rows.setValue(
                        Collections.singletonList(new Report("id", "Preview", Report.Type.COMMENT,
                                Report.Reason.SPAM, Report.Status.NEW, null, null)));
            });
            onView(withId(R.id.report_withdraw)).perform(click());
            onView(withText(R.string.report_confirm)).check(matches(isDisplayed()));
            onView(withText(android.R.string.cancel)).perform(click());
            scenario.onActivity(activity -> new ViewModelProvider(activity).get(MyReportsViewModel.class)
                    .rows.setValue(Collections.singletonList(new Report("id", "Preview",
                            Report.Type.COMMENT, Report.Reason.SPAM, Report.Status.REJECTED,
                            null, "Reviewed"))));
            onView(withText("Reviewed")).check(matches(isDisplayed()));
            onView(withId(R.id.report_withdraw)).check(matches(not(isDisplayed())));
        }
    }

    private static void checkButtonColor(int color) {
        onView(withId(R.id.report_submit)).inRoot(isDialog()).check((view, error) -> {
            if (error != null) throw error;
            MaterialButton button = (MaterialButton) view;
            assertEquals(button.getContext().getColor(color),
                    button.getBackgroundTintList().getColorForState(button.getDrawableState(), 0));
        });
    }

    @Test public void otherRequiresDetailsAndRetainsSelection() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> ReportBottomSheet.open(activity.getSupportFragmentManager(),
                    new Report.Target(Report.Type.RECIPE, "", "", Report.Target.TITLE, null)));
            onView(withId(R.id.report_submit)).inRoot(isDialog()).check(matches(not(isEnabled())));
            scenario.onActivity(activity -> {
                Spinner spinner = activity.getSupportFragmentManager().findFragmentByTag("report")
                        .requireView().findViewById(R.id.report_reasons);
                spinner.setSelection(spinner.getCount() - 1);
            });
            onView(withId(R.id.report_submit)).inRoot(isDialog()).check(matches(not(isEnabled())));
            checkButtonColor(R.color.profile_border);
            onView(withId(R.id.report_details)).inRoot(isDialog()).perform(replaceText("Details"));
            onView(withId(R.id.report_submit)).inRoot(isDialog()).check(matches(isEnabled()));
            checkButtonColor(R.color.dishly_primary);
            scenario.recreate();
            onView(withId(R.id.report_details)).inRoot(isDialog()).check(matches(withText("Details")));
            onView(withId(R.id.report_submit)).inRoot(isDialog()).check(matches(isEnabled()));
        }
    }
}
