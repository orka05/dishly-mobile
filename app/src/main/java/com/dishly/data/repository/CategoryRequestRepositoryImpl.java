package com.dishly.data.repository;

import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.CatalogItem.Group;
import com.dishly.domain.model.CategoryRequest;
import com.dishly.domain.model.CategoryRequest.Status;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.CatalogRepository.Result;
import com.dishly.domain.repository.CategoryRequestRepository;
import com.dishly.domain.repository.Subscription;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class CategoryRequestRepositoryImpl implements CategoryRequestRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final CollectionReference requests = db.collection("catalogSuggestions");
    private final CollectionReference catalog = db.collection("catalog");

    @Override public Subscription observe(boolean admin, Callback<List<CategoryRequest>> callback) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            callback.complete(null, Callback.Failure.DENIED);
            return () -> {};
        }
        Query query = admin ? requests.whereEqualTo("group", Group.INGREDIENT.key())
                : requests.whereEqualTo("requesterId", uid);
        ListenerRegistration listener = query.addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
            if (error != null) {
                callback.complete(null, FirebaseResult.failure(error));
                return;
            }
            if (snapshot.getMetadata().hasPendingWrites()) return;
            if (admin && snapshot.getMetadata().isFromCache()) {
                callback.complete(null, Callback.Failure.NETWORK);
                return;
            }
            List<CategoryRequest> rows = new ArrayList<>();
            try {
                for (DocumentSnapshot doc : snapshot) {
                    if (!doc.contains("status")) continue; // Legacy catalog suggestions
                    rows.add(new CategoryRequest(doc.getId(), doc.getString("name"), doc.getString("detail"),
                            doc.getString("ingredientId"), doc.getString("requesterId"), doc.getString("author"),
                            Objects.requireNonNull(doc.getDate("createdAt")),
                            Status.valueOf(doc.getString("status").toUpperCase(Locale.ROOT)),
                            doc.getString("itemId"), doc.getString("categoryName"), doc.getDate("decidedAt")));
                }
                rows.sort((a, b) -> b.createdAt.compareTo(a.createdAt));
            } catch (RuntimeException malformed) {
                callback.complete(null, Callback.Failure.OTHER);
                return;
            }
            callback.complete(rows, null);
        });
        return listener::remove;
    }

    @Override public void submit(String ingredientId, String name, String detail, Callback<Result> callback) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || ingredientId == null || !CatalogItem.validName(name) || detail.length() > 500) {
            callback.complete(Result.INVALID, null);
            return;
        }
        DocumentReference target = requests.document();
        FirebaseResult.deliver(db.runTransaction(tx -> {
            DocumentSnapshot profile = tx.get(db.collection("profiles").document(uid));
            Map<String, Object> data = new HashMap<>();
            data.put("group", Group.INGREDIENT.key());
            data.put("requesterId", uid);
            data.put("author", profile.getString("username"));
            data.put("ingredientId", ingredientId);
            data.put("name", name);
            data.put("folded", name.toLowerCase(Locale.ROOT));
            data.put("detail", detail);
            data.put("status", Status.PENDING.key());
            data.put("itemId", null);
            data.put("createdAt", FieldValue.serverTimestamp());
            tx.set(target, data);
            return Result.SAVED;
        }), callback);
    }

    @Override public void categories(Callback<List<CatalogItem>> callback) {
        catalog.whereEqualTo("active", true).whereEqualTo("group", Group.INGREDIENT.key())
                .get(Source.SERVER).addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.complete(null, FirebaseResult.failure(task.getException()));
                        return;
                    }
                    List<CatalogItem> options = new ArrayList<>();
                    for (DocumentSnapshot doc : task.getResult()) {
                        options.add(new CatalogItem(doc.getId(), Group.INGREDIENT,
                                doc.getString("name"), true, doc.getDate("updatedAt"), null, null));
                    }
                    Collator collator = Collator.getInstance();
                    options.sort((a, b) -> collator.compare(a.name, b.name));
                    callback.complete(options, null);
                });
    }

    @Override public void reject(CategoryRequest request, Callback<Result> callback) {
        decide(request, null, callback);
    }

    @Override public void suggestExisting(CategoryRequest request, CatalogItem category, Callback<Result> callback) {
        decide(request, Objects.requireNonNull(category), callback);
    }

    private void decide(CategoryRequest request, CatalogItem category, Callback<Result> callback) {
        DocumentReference ref = requests.document(request.id);
        FirebaseResult.deliver(db.runTransaction(tx -> {
            if (!Status.PENDING.key().equals(tx.get(ref).getString("status")))
                return Result.STALE;
            if (category == null) {
                tx.update(ref, decision(Status.REJECTED, null, null));
            } else {
                DocumentSnapshot item = tx.get(catalog.document(category.id));
                if (!Boolean.TRUE.equals(item.getBoolean("active"))
                        || !Group.INGREDIENT.key().equals(item.getString("group"))
                        || !category.name.equals(item.getString("name")))
                    return Result.STALE;
                tx.update(ref, decision(Status.RECATEGORIZED, category.id, category.name));
            }
            return Result.SAVED;
        }), callback);
    }

    // The decision is the persistent notification. Preserve its wording across catalog renames.
    static Map<String, Object> decision(Status status, String id, String name) {
        Map<String, Object> data = new HashMap<>();
        data.put("status", status.key());
        data.put("itemId", id);
        data.put("categoryName", name);
        data.put("decidedAt", FieldValue.serverTimestamp());
        return data;
    }
}
