package com.dishly.data.repository;

import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.CategoryRequest;
import com.dishly.domain.model.Suggestion;

import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.CatalogRepository;
import com.dishly.domain.repository.Subscription;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class CatalogRepositoryImpl implements CatalogRepository {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final CollectionReference items = db.collection("catalog");
    private final CollectionReference names = db.collection("catalogNames");
    private final CollectionReference suggestions = db.collection("catalogSuggestions");

    private static CatalogItem.Group group(DocumentSnapshot doc) {
        return CatalogItem.Group.valueOf(Objects.requireNonNull(doc.getString("group"))
                .toUpperCase(Locale.ROOT));
    }

    @Override
    public Subscription observeActive(Callback<List<CatalogItem>> callback) {
        return observeItems(items.whereEqualTo("active", true), callback);
    }

    private Subscription observeItems(Query query,
                                      Callback<List<CatalogItem>> callback) {
        return query.addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                callback.complete(null, FirebaseResult.failure(error));
                return;
            }
            List<CatalogItem> rows = new ArrayList<>();
            try {
                for (DocumentSnapshot doc : snapshot) {
                    rows.add(new CatalogItem(doc.getId(), group(doc),
                            Objects.requireNonNull(doc.getString("name")),
                            Boolean.TRUE.equals(doc.getBoolean("active")), doc.getDate("updatedAt"),
                            doc.getLong("usageCount"), doc.getString("examples")));
                }
            } catch (RuntimeException malformed) {
                callback.complete(null, Callback.Failure.OTHER);
                return;
            }
            callback.complete(rows, null);
        })::remove;
    }

    @Override
    public Subscription observe(Observer observer) {
        Subscription catalog = observeItems(items, (rows, error) -> {
            if (error != null) observer.failed(error);
            else observer.items(rows);
        });
        ListenerRegistration pending = suggestions.whereEqualTo("itemId", null)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        observer.failed(FirebaseResult.failure(error));
                        return;
                    }
                    List<Suggestion> rows = new ArrayList<>();
                    try {
                        for (DocumentSnapshot doc : snapshot) {
                            CatalogItem.Group group = group(doc);
                            if (!doc.contains("status") && group != CatalogItem.Group.ALLERGEN) {
                                rows.add(new Suggestion(doc.getId(), group,
                                        Objects.requireNonNull(doc.getString("name")),
                                        doc.getString("detail")));
                            }
                        }
                    } catch (RuntimeException malformed) {
                        observer.failed(Callback.Failure.OTHER);
                        return;
                    }
                    observer.suggestions(rows);
                });
        return () -> {
            catalog.remove();
            pending.remove();
        };
    }

    // Read both the item and its unique-name reservation before any writes.
    @Override
    public void save(CatalogItem original, CatalogItem.Group group, String input,
            boolean active, Suggestion source, Callback<Result> callback) {
        String name = CatalogItem.normalize(input);
        if (!CatalogItem.validName(name) || (original != null && original.group != group)
                || (source != null && (original != null || source.group != group))) {
            callback.complete(Result.INVALID, null);
            return;
        }
        DocumentReference target = original == null ? items.document() : items.document(original.id);
        DocumentReference key = names.document(CatalogItem.key(group, name));
        FirebaseResult.deliver(db.runTransaction(tx -> {
            if (original != null) {
                DocumentSnapshot current = tx.get(target);
                if (!original.name.equals(current.getString("name"))
                        || !Objects.equals(original.active, current.getBoolean("active"))
                        || !Objects.equals(original.updatedAt, current.getDate("updatedAt"))) {
                    return Result.STALE;
                }
            }
            DocumentSnapshot reserved = tx.get(key);
            if (reserved.exists() && !target.getId().equals(reserved.getString("itemId"))) {
                DocumentReference other = items.document(reserved.getString("itemId"));
                return Boolean.FALSE.equals(tx.get(other).getBoolean("active"))
                        ? Result.ARCHIVED
                        : Result.DUPLICATE;
            }
            if (source != null) {
                DocumentReference proposal = suggestions.document(source.id);
                DocumentSnapshot pending = tx.get(proposal);
                if (!source.name.equals(pending.getString("name"))
                        || !group.key().equals(pending.getString("group"))
                        || pending.get("itemId") != null)
                    return Result.STALE;
                if (pending.contains("status")) {
                    if (!CategoryRequest.Status.PENDING.key().equals(pending.getString("status")))
                        return Result.STALE;
                    tx.update(proposal, CategoryRequestRepositoryImpl.decision(
                            CategoryRequest.Status.ACCEPTED, target.getId(), name));
                    Map<String, Object> link = new HashMap<>();
                    link.put("itemId", target.getId());
                    link.put("suggestionId", source.id);
                    tx.set(db.collection("ingredientCategories")
                            .document(Objects.requireNonNull(pending.getString("ingredientId"))), link);
                } else {
                    tx.update(proposal, "itemId", target.getId());
                }
            }
            if (!reserved.exists()) {
                tx.set(key, Collections.singletonMap("itemId", target.getId()));
            }
            Map<String, Object> values = new HashMap<>();
            values.put("name", name);
            values.put("folded", name.toLowerCase(Locale.ROOT));
            values.put("active", active);
            values.put("updatedAt", FieldValue.serverTimestamp());
            if (original == null) {
                values.put("group", group.key());
                values.put("suggestionId", source == null ? null : source.id);
                tx.set(target, values);
            } else {
                DocumentReference previous = names.document(CatalogItem.key(group, original.name));
                if (!previous.equals(key))
                    tx.delete(previous);
                tx.update(target, values);
            }
            return Result.SAVED;
        }), callback);
    }
}
