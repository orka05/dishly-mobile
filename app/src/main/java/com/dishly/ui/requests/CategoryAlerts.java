package com.dishly.ui.requests;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.NotificationCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.dishly.AppDependencies;
import com.dishly.MainActivity;
import com.dishly.R;
import com.dishly.domain.model.CategoryRequest;
import com.dishly.domain.model.CategoryRequest.Status;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.auth.AuthViewModel;

import java.util.Collections;
import java.util.List;

public final class CategoryAlerts implements DefaultLifecycleObserver {
    private static final String CHANNEL = "category_requests";
    private final MainActivity activity;
    private final NavigationViewModel navigation;
    private final AuthRepository auth = AppDependencies.auth();
    private final NotificationManager manager;
    private final SharedPreferences delivered;
    private final ActivityResultLauncher<String> permission;
    private Subscription subscription;
    private List<CategoryRequest> rows = Collections.emptyList();
    private String uid;
    private boolean admin;
    private int generation;

    public CategoryAlerts(MainActivity activity, NavigationViewModel navigation, AuthViewModel session) {
        this.activity = activity;
        this.navigation = navigation;
        manager = activity.getSystemService(NotificationManager.class);
        delivered = activity.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                    activity.getString(R.string.request_channel), NotificationManager.IMPORTANCE_DEFAULT));
        }
        permission = activity.registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                granted -> publish());
        activity.getLifecycle().addObserver(this);
        session.screen().observe(activity, screen -> {
            if (screen == AuthViewModel.Screen.SIGNED_IN) connect();
            else {
                if (uid != null) {
                    for (android.service.notification.StatusBarNotification alert : manager.getActiveNotifications())
                        if (alert.getTag() != null && alert.getTag().startsWith(CHANNEL))
                            manager.cancel(alert.getTag(), alert.getId());
                }
                disconnect();
            }
        });
    }

    private void disconnect() {
        generation++;
        if (subscription != null) subscription.remove();
        subscription = null;
        rows = Collections.emptyList();
        uid = null;
    }

    private void connect() {
        disconnect();
        int version = generation;
        String account = auth.userId();
        if (account == null) return;
        auth.checkAdmin(false, (allowed, error) -> {
            if (version != generation || !account.equals(auth.userId())) return;
            uid = account;
            admin = Boolean.TRUE.equals(allowed);
            openNotification();
            if (Build.VERSION.SDK_INT >= 33 && !manager.areNotificationsEnabled()
                    && !delivered.getBoolean("asked", false)) {
                delivered.edit().putBoolean("asked", true).apply();
                permission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
            subscription = AppDependencies.categoryRequests().observe(admin, (items, failure) -> {
                if (version != generation || failure != null) return;
                rows = items;
                publish();
            });
        });
    }

    public void openNotification() {
        Intent intent = activity.getIntent();
        if (uid == null || !uid.equals(intent.getStringExtra("requestOwner"))) return;
        boolean review = intent.getBooleanExtra("requestReview", false);
        intent.removeExtra("requestOwner");
        if (!review || admin) navigation.openRequests(review);
    }

    private void publish() {
        if (uid == null || !uid.equals(auth.userId()) || !manager.areNotificationsEnabled()) return;
        if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;
        for (CategoryRequest row : rows) {
            if (!row.notifyUser(uid, admin)) continue;
            boolean review = row.status == Status.PENDING;
            String key = uid + "/" + row.id + "/" + row.status.key();
            if (delivered.getBoolean(key, false)) continue;
            Intent launch = new Intent(activity, MainActivity.class)
                    .setAction(CHANNEL + "." + key)
                    .putExtra("requestOwner", uid).putExtra("requestReview", review)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent open = PendingIntent.getActivity(activity, 0, launch,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            String title = review ? activity.getString(R.string.request_new_alert)
                    : activity.getString(R.string.request_decision, row.name);
            String body = review ? row.name + " · " + row.author : RequestsFragment.result(activity, row);
            manager.notify(CHANNEL + row.id, 1, new NotificationCompat.Builder(activity, CHANNEL)
                    .setSmallIcon(R.drawable.catalog_message).setContentTitle(title).setContentText(body)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                    .setContentIntent(open).setAutoCancel(true).build());
            delivered.edit().putBoolean(key, true).apply();
        }
    }

    @Override public void onResume(LifecycleOwner owner) { publish(); }
    @Override public void onDestroy(LifecycleOwner owner) { disconnect(); }
}
