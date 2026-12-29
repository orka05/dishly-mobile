package com.dishly.data.repository;

import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.model.Profile;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.ProfileRepository;
import com.dishly.domain.repository.Subscription;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class ProfileRepositoryImpl implements ProfileRepository {
    private final String authorId;
    private final String authorName;

    public ProfileRepositoryImpl() {
        this(null, null);
    }

    public ProfileRepositoryImpl(String authorId, String authorName) {
        this.authorId = authorId;
        this.authorName = authorName;
    }

    @Override
    public Subscription observeCurrent(Callback<Profile> callback) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        String uid = auth.getUid();
        if (uid == null) {
            callback.complete(null, Callback.Failure.INVALID_USER);
            return () -> {
            };
        }
        if (authorName != null && authorId == null) {
            callback.complete(new Profile(authorName, "", "", "", 0), null);
            return () -> {
            };
        }
        ListenerRegistration listener = FirebaseFirestore.getInstance().collection("profiles")
                .document(authorId == null ? uid : authorId)
                .addSnapshotListener((snapshot, error) -> {
                    if (!uid.equals(auth.getUid()))
                        return;
                    if (error != null) {
                        callback.complete(null, FirebaseResult.failure(error));
                        return;
                    }
                    Profile profile = map(snapshot == null ? null : snapshot.getData());
                    callback.complete(profile, profile == null ? Callback.Failure.OTHER : null);
                });
        return listener::remove;
    }

    @Override
    public void update(Profile original, String location, String bio, byte[] photo,
            boolean removePhoto, Callback<Result> callback) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || authorName != null) {
            callback.complete(null, Callback.Failure.INVALID_USER);
            return;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference account = db.collection("profiles").document(uid);
        Map<String, Object> changes = new HashMap<>();
        changes.put("location", location);
        changes.put("bio", bio);
        if (removePhoto) {
            changes.put("photo", FieldValue.delete());
            changes.put("photoUrl", FieldValue.delete());
        } else if (photo != null)
            changes.put("photo", Blob.fromBytes(photo));
        FirebaseResult.deliver(db.runTransaction(transaction -> {
            Profile current = map(transaction.get(account).getData());
            if (current == null || !current.username.equals(original.username)
                    || !current.location.equals(original.location) || !current.bio.equals(original.bio)
                    || (removePhoto && (!Arrays.equals(current.photo, original.photo)
                            || !current.photoUrl.equals(original.photoUrl)))) {
                return Result.STALE;
            }
            transaction.update(account, changes);
            if (removePhoto) {
                transaction.delete(db.collection("avatars").document(uid));
            } else if (photo != null) {
                transaction.set(db.collection("avatars").document(uid),
                        java.util.Collections.singletonMap("photo", changes.get("photo")));
            }
            return Result.SAVED;
        }), callback);
    }

    static Profile map(Map<String, Object> data) {
        if (data == null)
            return null;
        String username = text(data.get("username"));
        if (username.trim().isEmpty())
            return null;
        Object count = data.get("recipeCount");
        Object photo = data.get("photo");
        return new Profile(username, text(data.get("location")), text(data.get("bio")),
                text(data.get("photoUrl")), count instanceof Number ? ((Number) count).longValue() : 0,
                photo instanceof Blob ? ((Blob) photo).toBytes() : null);
    }

    private static String text(Object value) {
        return value instanceof String ? (String) value : "";
    }
}