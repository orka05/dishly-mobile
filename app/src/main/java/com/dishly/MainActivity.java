package com.dishly;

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
import androidx.lifecycle.ViewModelProvider;

import com.dishly.auth.ui.AccountFragment;
import com.dishly.auth.ui.AuthViewModel;
import com.dishly.auth.ui.AuthViewModel.Screen;
import com.dishly.auth.ui.CompleteProfileFragment;
import com.dishly.auth.ui.EmailVerificationFragment;
import com.dishly.auth.ui.LoginFragment;
import com.dishly.auth.ui.RegisterFragment;
import com.dishly.auth.ui.RetryFragment;
import com.dishly.auth.ui.WelcomeFragment;
import com.dishly.catalog.ui.CatalogFragment;

public class MainActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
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
        OnBackPressedCallback back = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { model.back(); }
        };
        getOnBackPressedDispatcher().addCallback(this, back);
        FragmentManager manager = getSupportFragmentManager();
        model.screen().observe(this, screen -> {
            back.setEnabled(model.busy() || screen == Screen.LOGIN || screen == Screen.REGISTER || screen == Screen.ACCOUNT || screen == Screen.CATALOG);
            Fragment current = manager.findFragmentById(R.id.screen_container);
            Class<? extends Fragment> target = destination(screen);
            if (model.busy() || !target.isInstance(current)) {
                WindowCompat.getInsetsController(getWindow(), container).hide(WindowInsetsCompat.Type.ime());
            }
            if (!target.isInstance(current)) {
                manager.beginTransaction().setReorderingAllowed(true)
                        .replace(R.id.screen_container, target, null).commit();
            }
        });
    }

    private static Class<? extends Fragment> destination(Screen screen) {
        switch (screen) {
            case WELCOME: return WelcomeFragment.class;
            case LOGIN: return LoginFragment.class;
            case REGISTER: return RegisterFragment.class;
            case COMPLETE: return CompleteProfileFragment.class;
            case VERIFY: return EmailVerificationFragment.class;
            case RECIPE: return com.dishly.recipe.RecipeFragment.class;
            case ACCOUNT: return AccountFragment.class;
            case CATALOG: return CatalogFragment.class;
            case RETRY: return RetryFragment.class;
            default: throw new IllegalArgumentException(screen.name());
        }
    }
}