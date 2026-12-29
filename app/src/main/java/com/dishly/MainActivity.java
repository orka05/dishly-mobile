package com.dishly;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.ui.profile.ProfileFragment;
import com.dishly.ui.requests.RequestsFragment;
import com.dishly.ui.requests.CategoryAlerts;
import com.dishly.ui.report.MyReportsFragment;
import com.dishly.ui.report.ManageReportsFragment;
import com.dishly.ui.report.MyReportsViewModel;
import com.dishly.ui.home.HomeFragment;
import com.dishly.ui.home.SearchFragment;
import com.dishly.ui.auth.AuthViewModel;
import com.dishly.ui.auth.AuthViewModel.Screen;
import com.dishly.ui.auth.CompleteProfileFragment;
import com.dishly.ui.auth.EmailVerificationFragment;
import com.dishly.ui.auth.LoginFragment;
import com.dishly.ui.auth.RegisterFragment;
import com.dishly.ui.auth.RetryFragment;
import com.dishly.ui.auth.WelcomeFragment;
import com.dishly.ui.catalog.CatalogFragment;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.NavigationViewModel.Destination;
import com.dishly.ui.recipe.RecipeFragment;

public class MainActivity extends AppCompatActivity {
    private CategoryAlerts categoryAlerts;

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        categoryAlerts.openNotification();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        View container = findViewById(R.id.screen_container);
        WindowCompat.getInsetsController(getWindow(), container).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), container).setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(container, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });

        AuthViewModel model = new ViewModelProvider(this).get(AuthViewModel.class);
        NavigationViewModel navigation = new ViewModelProvider(this).get(NavigationViewModel.class);
        categoryAlerts = new CategoryAlerts(this, navigation, model);
        MyReportsViewModel reports = new ViewModelProvider(this).get(MyReportsViewModel.class);
        model.screen().observe(this, screen -> reports.setSignedIn(screen == Screen.SIGNED_IN));
        reports.notifications.observe(this, message -> {
            if (message != null) {
                com.google.android.material.snackbar.Snackbar.make(container, message,
                        com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
                reports.notifications.setValue(null);
            }
        });
        OnBackPressedCallback back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (model.screen().getValue() == Screen.SIGNED_IN)
                    navigation.back();
                else
                    model.back();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, back);
        FragmentManager manager = getSupportFragmentManager();
        Transformations.switchMap(model.screen(), state -> {
            if (state == Screen.SIGNED_IN)
                return navigation.destination();
            navigation.reset();
            return new MutableLiveData<>(Destination.HOME);
        }).observe(this, route -> {
            Screen screen = model.screen().getValue();
            back.setEnabled(model.busy() || screen == Screen.LOGIN || screen == Screen.REGISTER
                    || (screen == Screen.SIGNED_IN && route != Destination.HOME));
            Fragment current = manager.findFragmentById(R.id.screen_container);
            Class<? extends Fragment> target = destination(screen, route);
            if (model.busy() || !target.isInstance(current)) {
                WindowCompat.getInsetsController(getWindow(), container).hide(WindowInsetsCompat.Type.ime());
            }
            boolean review = route == Destination.REVIEW;
            boolean switchRequests = current instanceof RequestsFragment && target == RequestsFragment.class
                    && current.requireArguments().getBoolean("review") != review;
            boolean switchProfile = current instanceof ProfileFragment && target == ProfileFragment.class
                    && current.requireArguments().containsKey("authorName") != (route == Destination.AUTHOR);
            if (!target.isInstance(current) || switchRequests || switchProfile) {
                Bundle args = new Bundle();
                if (route == Destination.AUTHOR && target == ProfileFragment.class) {
                    args.putString("authorId", navigation.authorId);
                    args.putString("authorName", navigation.authorName);
                }
                if (target == RequestsFragment.class)
                    args.putBoolean("review", review);
                if (target == RecipeFragment.class)
                    args.putString("recipeId", navigation.recipeId);
                manager.beginTransaction().setReorderingAllowed(true)
                        .replace(R.id.screen_container, target, args).commit();
            }
        });
    }

    private static Class<? extends Fragment> destination(Screen screen, Destination route) {
        switch (screen) {
            case WELCOME:
                return WelcomeFragment.class;
            case LOGIN:
                return LoginFragment.class;
            case REGISTER:
                return RegisterFragment.class;
            case COMPLETE:
                return CompleteProfileFragment.class;
            case VERIFY:
                return EmailVerificationFragment.class;
            case SIGNED_IN:
                if (route == Destination.SEARCH)
                    return SearchFragment.class;
                if (route == Destination.ACCOUNT || route == Destination.AUTHOR)
                    return ProfileFragment.class;
                if (route == Destination.MODERATION)
                    return ManageReportsFragment.class;
                if (route == Destination.REPORTS)
                    return MyReportsFragment.class;
                if (route == Destination.REQUESTS || route == Destination.REVIEW)
                    return RequestsFragment.class;
                if (route == Destination.CATALOG)
                    return CatalogFragment.class;
                return route == Destination.RECIPE ? RecipeFragment.class : HomeFragment.class;
            case RETRY:
                return RetryFragment.class;
            default:
                throw new IllegalArgumentException(screen.name());
        }
    }
}