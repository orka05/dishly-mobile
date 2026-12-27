package com.dishly;

import com.google.firebase.FirebaseApp;

import android.content.Context;
import android.content.res.Configuration;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Locale;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;

/**
 * Instrumented test, which will execute on an Android device.
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {
    @Test
    public void useAppContext() {
        // Context of the app under test.
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.dishly", appContext.getPackageName());
        assertEquals(appContext.getString(R.string.project_id), FirebaseApp.getInstance().getOptions().getProjectId());
    }

    @Test
    public void splashShowsBrandAndActionsAfterRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.recreate();
            scenario.onActivity(activity -> {
                TextView brand = activity.findViewById(R.id.brand_name);
                TextView getStarted = activity.findViewById(R.id.get_started_button);
                TextView login = activity.findViewById(R.id.login_button);
                assertEquals(ResourcesCompat.getFont(activity, R.font.nunito_extra_bold),
                        brand.getTypeface());
                assertEquals(ResourcesCompat.getFont(activity, R.font.dm_sans_medium),
                        getStarted.getTypeface());
                assertEquals(ResourcesCompat.getFont(activity, R.font.dm_sans),
                        login.getTypeface());
            });
            onView(withId(R.id.brand_name)).check(matches(withText(R.string.app_name)));
            onView(withId(R.id.get_started_button)).check(matches(isDisplayed()));
            onView(withId(R.id.login_button)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void splashActionsExplainThatAuthenticationIsPending() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.get_started_button)).perform(click());
            onView(withText(R.string.registration_pending)).check(matches(isDisplayed()));
            onView(withText(R.string.action_close)).perform(click());
            onView(withId(R.id.login_button)).perform(click());
            onView(withText(R.string.login_pending)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void splashResourcesSupportEnglishAndSerbian() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Configuration english = new Configuration(context.getResources().getConfiguration());
        english.setLocale(Locale.ENGLISH);
        Context englishContext = context.createConfigurationContext(english);
        assertEquals("Get Started", englishContext.getString(R.string.splash_get_started));

        Configuration serbian = new Configuration(context.getResources().getConfiguration());
        serbian.setLocale(Locale.forLanguageTag("sr"));
        Context serbianContext = context.createConfigurationContext(serbian);
        assertEquals("Započni", serbianContext.getString(R.string.splash_get_started));
        assertEquals("Prijava", serbianContext.getString(R.string.login_title));
    }
}