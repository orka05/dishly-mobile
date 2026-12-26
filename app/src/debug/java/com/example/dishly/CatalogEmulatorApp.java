package com.example.dishly;

import android.app.Application;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public final class CatalogEmulatorApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp.initializeApp(this, new FirebaseOptions.Builder()
                .setProjectId("demo-dishly")
                .setApplicationId("1:123456789:android:abcdef")
                .setApiKey("demo-dishly")
                .build());
        FirebaseAuth.getInstance().useEmulator("127.0.0.1", 9099);
        FirebaseFirestore.getInstance().useEmulator("127.0.0.1", 8080);
    }
}
