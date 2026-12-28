package com.dishly;

import com.google.firebase.FirebaseApp;
import com.dishly.ui.auth.PasswordDialog;
import com.dishly.ui.auth.LoginFragment;
import com.dishly.ui.auth.RegisterFragment;
import com.dishly.ui.auth.WelcomeFragment;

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
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static org.hamcrest.Matchers.not;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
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
    public void splashOpensAccountFormsAndValidatesInput() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.get_started_button)).perform(click());
            onView(withId(R.id.auth_title)).check(matches(withText(R.string.registration_title)));
            onView(withId(R.id.account_name)).perform(replaceText("Test_1"));
            onView(withId(R.id.account_email)).perform(replaceText("test@example.com"));
            onView(withId(R.id.account_password)).perform(replaceText("invalid"));
            onView(withId(R.id.auth_submit)).check(matches(not(isEnabled())));
            onView(withId(R.id.account_password)).perform(replaceText("valid123"));
            onView(withId(R.id.auth_submit)).check(matches(isEnabled()));
            scenario.recreate();
            onView(withId(R.id.auth_title)).check(matches(withText(R.string.registration_title)));
                scenario.onActivity(activity -> assertEquals(RegisterFragment.class, activity.getSupportFragmentManager()
                    .findFragmentById(R.id.screen_container).getClass()));
            onView(withId(R.id.auth_switch)).perform(click());
                onView(withId(R.id.account_email)).check(matches(withText("test@example.com")));
            onView(withId(R.id.account_password)).check(matches(withText("")));
            onView(withId(R.id.auth_back)).perform(click());
            onView(withId(R.id.login_button)).perform(click());
            onView(withId(R.id.auth_title)).check(matches(withText(R.string.login_title)));
            onView(withId(R.id.email_label)).check(matches(withText(R.string.auth_identifier)));
            onView(withId(R.id.account_password)).perform(replaceText("valid123"));
            onView(withId(R.id.account_email)).perform(replaceText("ab"));
            onView(withId(R.id.auth_submit)).check(matches(not(isEnabled())));
            onView(withId(R.id.account_email)).perform(replaceText("Test_1"));
            onView(withId(R.id.auth_submit)).check(matches(isEnabled()));
            onView(withId(R.id.account_email)).perform(replaceText("test@example.com"));
            onView(withId(R.id.auth_submit)).check(matches(isEnabled()));
                scenario.onActivity(activity -> assertEquals(LoginFragment.class, activity.getSupportFragmentManager()
                    .findFragmentById(R.id.screen_container).getClass()));
                androidx.test.espresso.Espresso.pressBack();
                onView(withId(R.id.get_started_button)).check(matches(isDisplayed()));
                scenario.onActivity(activity -> assertEquals(WelcomeFragment.class, activity.getSupportFragmentManager()
                    .findFragmentById(R.id.screen_container).getClass()));
        }
    }

    @Test
    public void passwordDialogsStartWithCurrentPasswordAndValidateResetEmail() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> PasswordDialog.open(activity.getSupportFragmentManager(), null));
            onView(withId(R.id.password_prompt)).inRoot(isDialog()).check(matches(withText(R.string.password_current)));
            onView(withId(R.id.current_password)).inRoot(isDialog()).perform(replaceText("current123"));
            onView(withId(R.id.new_password)).inRoot(isDialog()).perform(replaceText("newpass123"));
            onView(withId(R.id.confirm_password)).inRoot(isDialog()).perform(replaceText("newpass124"));
            onView(withId(R.id.dialog_submit)).inRoot(isDialog()).perform(click());
            onView(withText(R.string.password_mismatch)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withId(R.id.dialog_cancel)).inRoot(isDialog()).perform(click());
            scenario.onActivity(
                    activity -> PasswordDialog.open(activity.getSupportFragmentManager(), "test@example.com"));
            onView(withId(R.id.password_input)).inRoot(isDialog()).check(matches(withText("test@example.com")));
            onView(withId(R.id.password_input)).inRoot(isDialog()).perform(replaceText("invalid"));
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            onView(withText(R.string.auth_invalid_email)).inRoot(isDialog()).check(matches(isDisplayed()));
            scenario.recreate();
            onView(withId(R.id.password_prompt)).inRoot(isDialog()).check(matches(withText(R.string.auth_email)));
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