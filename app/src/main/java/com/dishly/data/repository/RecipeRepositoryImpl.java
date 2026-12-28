package com.dishly.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.model.RecipeComment;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.RecipeRepository;
import com.dishly.domain.repository.Subscription;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class RecipeRepositoryImpl implements RecipeRepository {
    private final CollectionReference ratings;
    private final CollectionReference comments;
    private final String uid;
    private final SharedPreferences preferences;

    public RecipeRepositoryImpl(Context context) {
        DocumentReference recipe = FirebaseFirestore.getInstance().document("recipes/lemon-chicken-orzo");
        ratings = recipe.collection("ratings");
        comments = recipe.collection("comments");
        uid = Objects.requireNonNull(FirebaseAuth.getInstance().getUid());
        preferences = context.getSharedPreferences("recipe", Context.MODE_PRIVATE);
    }

    @Override public Subscription visibility(Callback<Visibility> callback) {
        CollectionReference markers = FirebaseFirestore.getInstance().collection("moderation");
        Boolean[] hidden = new Boolean[2];
        ListenerRegistration[] listeners = new ListenerRegistration[2];
        String[] keys = {"recipe-lemon-chicken-orzo", "cover-lemon-chicken-orzo-v1"};
        for (int i = 0; i < keys.length; i++) {
            int index = i;
            listeners[i] = markers.document(keys[i]).addSnapshotListener((snapshot, error) -> {
                if (error != null) {
                    hidden[index] = null;
                    callback.complete(null, FirebaseResult.failure(error));
                    return;
                }
                hidden[index] = snapshot.exists();
                if (hidden[0] != null && hidden[1] != null)
                    callback.complete(hidden[0] ? Visibility.REMOVED :
                            hidden[1] ? Visibility.NO_COVER : Visibility.VISIBLE, null);
            });
        }
        return () -> { for (ListenerRegistration listener : listeners) listener.remove(); };
    }

    @Override
    public boolean favorite() {
        return preferences.getBoolean("favorite-" + uid, false);
    }

    @Override
    public void setFavorite(boolean selected) {
        preferences.edit().putBoolean("favorite-" + uid, selected).apply();
    }

    @Override
    public Subscription observe(Callback<RatingSummary> scores, Callback<List<RecipeComment>> discussion) {
        ListenerRegistration ratingListener = ratings.addSnapshotListener((snapshot, error) -> {
            if (snapshot == null) {
                scores.complete(null, FirebaseResult.failure(error));
                return;
            }
            RatingSummary summary = new RatingSummary();
            for (DocumentSnapshot doc : snapshot) {
                Long stars = doc.getLong("stars");
                if (stars != null)
                    summary.add(stars.intValue(), doc.getId().equals(uid));
            }
            scores.complete(summary, null);
        });
        ListenerRegistration commentListener = comments.orderBy("created").addSnapshotListener((snapshot, error) -> {
            if (snapshot == null) {
                discussion.complete(null, FirebaseResult.failure(error));
                return;
            }
            List<RecipeComment> rows = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot) {
                List<byte[]> photos = new ArrayList<>();
                Object stored = doc.get("photos");
                if (stored instanceof List<?>) {
                    for (Object photo : (List<?>) stored) {
                        if (photo instanceof Blob)
                            photos.add(((Blob) photo).toBytes());
                    }
                }
                rows.add(new RecipeComment(doc.getId(), doc.getString("uid"), doc.getString("author"), doc.getString("parent"),
                        doc.getString("text"),
                        doc.getDate("created", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                        photos, uid.equals(doc.getString("uid"))));
            }
            discussion.complete(rows, null);
        });
        return () -> {
            ratingListener.remove();
            commentListener.remove();
        };
    }

    @Override
    public void rate(int stars, Callback<Void> callback) {
        FirebaseResult.deliver(ratings.document(uid).set(Collections.singletonMap("stars", stars)), callback);
    }

    @Override
    public void delete(String id, Callback<Void> callback) {
        FirebaseResult.deliver(comments.document(id).delete(), callback);
    }

    @Override
    public void save(String editId, String parent, String author, String text,
            List<byte[]> photos, Callback<Void> callback) {
        List<Blob> attachments = new ArrayList<>();
        for (byte[] photo : photos)
            attachments.add(Blob.fromBytes(photo));
        Map<String, Object> data = new HashMap<>();
        data.put("text", text);
        data.put("photos", attachments);
        if (editId != null) {
            FirebaseResult.deliver(comments.document(editId).update(data), callback);
            return;
        }
        data.put("uid", uid);
        data.put("author", author);
        data.put("parent", parent);
        data.put("created", FieldValue.serverTimestamp());
        FirebaseResult.deliver(comments.document().set(data), callback);
    }
}