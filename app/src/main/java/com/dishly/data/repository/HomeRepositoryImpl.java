package com.dishly.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.dishly.R;
import com.dishly.data.local.WebRecipes;
import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.HomeRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.domain.service.HomeFeed;
import com.dishly.domain.service.HomeFeed.Section;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class HomeRepositoryImpl implements HomeRepository {
    private final Context context;
    private final String uid;
    private final SharedPreferences local;
    private final SharedPreferences favorites;

    public HomeRepositoryImpl(Context context) {
        this.context = context.getApplicationContext();
        uid = Objects.requireNonNull(FirebaseAuth.getInstance().getUid());
        local = context.getSharedPreferences("home-" + uid, Context.MODE_PRIVATE);
        favorites = context.getSharedPreferences("recipe", Context.MODE_PRIVATE);
    }

    @Override public List<HomeRecipe> recipes() {
        return WebRecipes.read(context.getResources());
    }

    @Override public RatingSummary initialRatings(String id) {
        RatingSummary summary = new RatingSummary();
        // Only debug builds supply the votes from the web seed. Never refresh their date on launch.
        for (String row : context.getResources().getStringArray(R.array.home_imported_ratings)) {
            String[] values = row.split(",");
            if (!values[0].equals(id)) continue;
            long now = System.currentTimeMillis();
            long seeded = local.getLong("importedAt", 0);
            if (seeded == 0) {
                seeded = now;
                local.edit().putLong("importedAt", now).apply();
            }
            long since = HomeFeed.monthStart(now);
            for (int i = 1; i < values.length; i++)
                summary.addDated(Integer.parseInt(values[i]), false, seeded, since, now);
        }
        return summary;
    }

    @Override public Subscription ratings(String id, Callback<RatingSummary> callback) {
        ListenerRegistration listener = FirebaseFirestore.getInstance().collection("recipes")
                .document(id).collection("ratings").addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.complete(null, FirebaseResult.failure(error));
                        return;
                    }
                    RatingSummary result = initialRatings(id);
                    long now = System.currentTimeMillis();
                    long since = HomeFeed.monthStart(now);
                    for (DocumentSnapshot doc : snapshot) {
                        Long stars = doc.getLong("stars");
                        Date date = doc.getDate("ratedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                        if (stars != null)
                            result.addDated(stars.intValue(), doc.getId().equals(uid),
                                    date == null ? 0 : date.getTime(), since, now);
                    }
                    callback.complete(result, null);
                });
        return listener::remove;
    }

    // Keep the original preference for the previously single recipe.
    private String favoriteKey(String id) {
        return "lemon-chicken-orzo".equals(id) ? "favorite-" + uid : "favorite-" + uid + ":" + id;
    }

    boolean favorite(String id) {
        return favorites.getBoolean(favoriteKey(id), false);
    }

    void favorite(String id, boolean selected) {
        favorites.edit().putBoolean(favoriteKey(id), selected).apply();
    }

    @Override public Map<String, Long> history(Section section) {
        Map<String, Long> result = new HashMap<>();
        if (section == Section.FAVORITES) {
            for (HomeRecipe recipe : recipes())
                if (favorite(recipe.id)) result.put(recipe.id, 0L);
        } else {
            String prefix = section.name() + ":";
            for (Map.Entry<String, ?> entry : local.getAll().entrySet()) {
                if (entry.getKey().startsWith(prefix) && entry.getValue() instanceof Long)
                    result.put(entry.getKey().substring(prefix.length()), (Long) entry.getValue());
            }
        }
        return result;
    }

    @Override public void record(Section section, String id) {
        local.edit().putLong(section.name() + ":" + id, System.currentTimeMillis()).apply();
    }

    @Override public void setPlanned(String id, boolean planned) {
        if (planned) record(Section.PLAN, id);
        else local.edit().remove(Section.PLAN.name() + ":" + id).apply();
    }

    @Override public Set<String> ingredients() {
        return new HashSet<>(local.getStringSet("ingredients", Collections.emptySet()));
    }

    @Override public void setIngredients(Set<String> ids) {
        local.edit().putStringSet("ingredients", new HashSet<>(ids)).apply();
    }
}
