package com.dishly.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.HomeRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.domain.service.HomeFeed;
import com.dishly.domain.service.HomeFeed.Section;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;

import java.util.ArrayList;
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
    private final CollectionReference savedRecipes;
    private final DocumentReference pantry;
    private static final Set<String> migrating = new HashSet<>();

    public HomeRepositoryImpl(Context context) {
        this.context = context.getApplicationContext();
        uid = Objects.requireNonNull(FirebaseAuth.getInstance().getUid());
        local = context.getSharedPreferences("home-" + uid, Context.MODE_PRIVATE);
        DocumentReference profile = FirebaseFirestore.getInstance().collection("profiles").document(uid);
        savedRecipes = profile.collection("favorites");
        pantry = profile.collection("activity").document("pantry");
    }

    @Override
    public List<HomeRecipe> recipes() {
        return RecipeCatalog.read(context.getResources());
    }

    @Override
    public RatingSummary initialRatings(String id) {
        return RecipeCatalog.initialRatings(id);
    }

    @Override
    public Subscription ratings(String id, Callback<RatingSummary> callback) {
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

    private void importFavorites() {
        if (local.getBoolean("cloudFavoritesMigrated", false) || !migrating.add(uid))
            return;
        SharedPreferences legacy = context.getSharedPreferences("recipe", Context.MODE_PRIVATE);
        SharedPreferences.Editor cleanup = legacy.edit();
        SharedPreferences.Editor previous = local.edit();
        Set<String> ids = new HashSet<>();
        String prefix = "favorite-" + uid;
        for (Map.Entry<String, ?> entry : legacy.getAll().entrySet()) {
            String key = entry.getKey();
            if (!key.equals(prefix) && !key.startsWith(prefix + ":"))
                continue;
            String id = key.equals(prefix) ? "lemon-chicken-orzo" : key.substring(prefix.length() + 1);
            if (Boolean.TRUE.equals(entry.getValue()))
                ids.add(id);
            cleanup.remove(key);
        }
        for (String key : local.getAll().keySet()) {
            if (!key.startsWith("PLAN:"))
                continue;
            ids.add(key.substring("PLAN:".length()));
            previous.remove(key);
        }
        WriteBatch batch = FirebaseFirestore.getInstance().batch();
        for (String id : ids) {
            batch.set(savedRecipes.document(id), Collections.singletonMap("recipeId", id));
        }
        Runnable finish = () -> {
            cleanup.apply();
            previous.putBoolean("cloudFavoritesMigrated", true).apply();
            migrating.remove(uid);
        };
        if (ids.isEmpty())
            finish.run();
        else
            batch.commit().addOnCompleteListener(task -> {
                if (task.isSuccessful())
                    finish.run();
                else
                    migrating.remove(uid);
            });
    }

    @Override
    public Subscription favorites(Callback<Set<String>> callback) {
        importFavorites();
        ListenerRegistration listener = savedRecipes.addSnapshotListener((snapshot, error) -> {
            if (!uid.equals(FirebaseAuth.getInstance().getUid()))
                return;
            if (error != null) {
                callback.complete(null, FirebaseResult.failure(error));
                return;
            }
            Set<String> ids = new HashSet<>();
            for (DocumentSnapshot document : snapshot)
                ids.add(document.getId());
            callback.complete(ids, null);
        });
        return listener::remove;
    }

    @Override
    public void setFavorite(String id, boolean selected, Callback<Void> callback) {
        if (!uid.equals(FirebaseAuth.getInstance().getUid()))
            return;
        DocumentReference document = savedRecipes.document(id);
        (selected ? document.set(Collections.singletonMap("recipeId", id)) : document.delete())
                .addOnCompleteListener(task -> {
                    if (uid.equals(FirebaseAuth.getInstance().getUid()))
                        callback.complete(null,
                                task.isSuccessful() ? null : FirebaseResult.failure(task.getException()));
                });
    }

    @Override
    public Subscription observePantry(Callback<Void> callback) {
        if (local.getBoolean("pantryPending", false))
            uploadPantry(ingredients());
        ListenerRegistration listener = pantry.addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
            if (!uid.equals(FirebaseAuth.getInstance().getUid()))
                return;
            if (error != null) {
                callback.complete(null, FirebaseResult.failure(error));
                return;
            }
            boolean confirmed = !snapshot.getMetadata().isFromCache() && !snapshot.getMetadata().hasPendingWrites();
            if (confirmed && !local.getBoolean("pantryPending", false)) {
                Object values = snapshot.get("ids");
                if (values instanceof List) {
                    Set<String> ids = new HashSet<>();
                    for (Object value : (List<?>) values)
                        if (value instanceof String)
                            ids.add((String) value);
                    local.edit().putStringSet("ingredients", ids).apply();
                } else if (!snapshot.exists() && !ingredients().isEmpty()) {
                    uploadPantry(ingredients());
                }
            }
            callback.complete(null, null);
        });
        return listener::remove;
    }

    @Override
    public Map<String, Long> history(Section section) {
        Map<String, Long> result = new HashMap<>();
        String prefix = section.name() + ":";
        for (Map.Entry<String, ?> entry : local.getAll().entrySet()) {
            if (entry.getKey().startsWith(prefix) && entry.getValue() instanceof Long)
                result.put(entry.getKey().substring(prefix.length()), (Long) entry.getValue());
        }
        return result;
    }

    @Override
    public void record(Section section, String id) {
        if (section != Section.VIEWED && section != Section.PREPARED)
            return;
        String key = section.name() + ":" + id;
        local.edit().putLong(key, System.currentTimeMillis()).apply();
    }

    @Override
    public Set<String> ingredients() {
        return new HashSet<>(local.getStringSet("ingredients", Collections.emptySet()));
    }

    @Override
    public void setIngredients(Set<String> ids) {
        local.edit().putStringSet("ingredients", new HashSet<>(ids)).putBoolean("pantryPending", true).apply();
        uploadPantry(ids);
    }

    private void uploadPantry(Set<String> ids) {
        Set<String> saved = new HashSet<>(ids);
        pantry.set(Collections.singletonMap("ids", new ArrayList<>(saved)))
                .addOnSuccessListener(ignored -> {
                    if (saved.equals(ingredients()))
                        local.edit().remove("pantryPending").apply();
                });
    }
}
