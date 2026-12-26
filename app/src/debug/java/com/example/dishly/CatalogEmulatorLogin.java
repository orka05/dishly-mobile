package com.example.dishly;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;

// Local test entry only. Both accounts and their claims come from the Auth emulator.
public final class CatalogEmulatorLogin extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String role = "admin".equals(getIntent().getStringExtra("account")) ? "admin" : "user";
        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.signOut();
        auth.signInWithEmailAndPassword(role + "@dishly.test", "local-dishly")
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        startActivity(new Intent(this, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    } else {
                        Toast.makeText(this, R.string.catalog_failure, Toast.LENGTH_LONG).show();
                    }
                    finish();
                });
    }
}
