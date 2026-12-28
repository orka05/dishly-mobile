package com.dishly.data.repository;

import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.model.Report;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.ReportRepository;
import com.dishly.domain.repository.Subscription;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.*;

public final class ReportRepositoryImpl implements ReportRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override public void publishExistingAvatar() {
        String uid = auth.getUid();
        if (uid == null) return;
        DocumentReference avatar = db.collection("avatars").document(uid);
        // Backfill photos saved before avatars had a separate public document.
        db.runTransaction(tx -> {
            if (!tx.get(avatar).exists()) {
                Blob photo = tx.get(db.collection("profiles").document(uid)).getBlob("photo");
                if (photo != null) tx.set(avatar, Collections.singletonMap("photo", photo));
            }
            return null;
        });
    }

    @Override public Subscription avatar(String uid, Callback<byte[]> callback) {
        return db.collection("avatars").document(uid).addSnapshotListener((doc, error) -> {
            Blob photo = doc == null ? null : doc.getBlob("photo");
            callback.complete(photo == null ? null : photo.toBytes(),
                    error == null ? null : FirebaseResult.failure(error));
        })::remove;
    }

    @Override public Subscription observe(Callback<List<Report>> callback) {
        String uid = auth.getUid();
        if (uid == null) return () -> {};
        return db.collection("reports").whereEqualTo("reporterId", uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (!uid.equals(auth.getUid())) return;
                    if (error != null) {
                        callback.complete(null, FirebaseResult.failure(error));
                        return;
                    }
                    List<Report> rows = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot) {
                        rows.add(map(doc));
                    }
                    rows.sort(Comparator.comparing((Report row) -> row.created,
                            Comparator.nullsLast(Comparator.reverseOrder())));
                    callback.complete(rows, null);
                })::remove;
    }

    static Report map(DocumentSnapshot doc) {
        return new Report(doc.getId(), doc.getString("contentPreview"),
                Report.Type.valueOf(doc.getString("targetType")),
                Report.Reason.valueOf(doc.getString("reason")),
                Report.Status.valueOf(doc.getString("status")),
                doc.getDate("createdAt"), doc.getString("rejectionReason"));
    }

    @Override public void submit(Report.Target target, Report.Reason reason, String details,
                                 Callback<Boolean> callback) {
        String uid = auth.getUid();
        if (uid == null || uid.equals(target.owner) || !reason.validDetails(details)
                || !Arrays.asList(target.type.reasons()).contains(reason)) {
            callback.complete(null, Callback.Failure.DENIED);
            return;
        }
        String key = target.key();
        DocumentReference latest = db.collection("profiles").document(uid)
                .collection("reportKeys").document(key);
        DocumentReference report = db.collection("reports").document();
        Map<String, Object> data = new HashMap<>();
        data.put("reporterId", uid);
        data.put("targetType", target.type.name());
        data.put("targetId", key);
        data.put("targetOwnerId", target.owner);
        data.put("recipeId", Report.Target.RECIPE_ID);
        data.put("commentId", target.comment);
        data.put("contentPreview", target.preview);
        data.put("reason", reason.name());
        data.put("description", details);
        data.put("status", "NEW");
        data.put("createdAt", FieldValue.serverTimestamp());
        FirebaseResult.deliver(db.runTransaction(tx -> {
            String previous = tx.get(latest).getString("id");
            if (previous != null && "NEW".equals(tx.get(db.collection("reports")
                    .document(previous)).getString("status"))) return false;
            data.put("reporterName", tx.get(db.collection("profiles").document(uid)).getString("username"));
            tx.set(report, data);
            tx.set(latest, Collections.singletonMap("id", report.getId()));
            return true;
        }), callback);
    }

    @Override public void withdraw(String id, Callback<Boolean> callback) {
        DocumentReference report = db.collection("reports").document(id);
        FirebaseResult.deliver(db.runTransaction(tx -> {
            if (!"NEW".equals(tx.get(report).getString("status"))) return false;
            tx.update(report, "status", "WITHDRAWN", "withdrawnAt", FieldValue.serverTimestamp());
            return true;
        }), callback);
    }
}
