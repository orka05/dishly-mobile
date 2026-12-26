package com.example.dishly;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.dishly.catalog.data.AdminAccess;
import com.example.dishly.catalog.ui.CatalogActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        View catalog = findViewById(R.id.open_catalog);
        new AdminAccess(getApplication()).observe(this, access ->
                catalog.setVisibility(access == AdminAccess.State.ALLOWED ? View.VISIBLE : View.GONE));
        catalog.setOnClickListener(view -> startActivity(new Intent(this, CatalogActivity.class)));
        findViewById(R.id.get_started_button).setOnClickListener(
                view -> showPendingScreen(R.string.registration_title, R.string.registration_pending));
        findViewById(R.id.login_button)
                .setOnClickListener(view -> showPendingScreen(R.string.login_title, R.string.login_pending));
    }

    private void showPendingScreen(int titleResId, int messageResId) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(titleResId)
                .setMessage(messageResId)
                .setPositiveButton(R.string.action_close, null)
                .show();
    }
}