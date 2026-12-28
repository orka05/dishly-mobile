package com.dishly.data.repository;

import com.dishly.data.remote.firebase.FirebaseResult;
import com.dishly.domain.model.Report;
import com.dishly.domain.model.ReportReview;
import com.dishly.domain.model.ReportReview.Content;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.ModerationRepository;
import com.dishly.domain.repository.Subscription;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.*;

public final class ModerationRepositoryImpl implements ModerationRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override public Subscription observe(Callback<List<ReportReview>> callback) {
        String uid = auth.getUid();
        return db.collection("reports").whereIn("status", Arrays.asList("NEW", "ACCEPTED", "REJECTED"))
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if (uid == null || !uid.equals(auth.getUid())) return;
                    if (error != null) {
                        callback.complete(null, FirebaseResult.failure(error));
                        return;
                    }
                    // Wait for server authorization before showing cached administrative data.
                    if (snapshot.getMetadata().hasPendingWrites()) return;
                    if (snapshot.getMetadata().isFromCache()) return;
                    List<ReportReview> rows = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot) {
                        rows.add(new ReportReview(doc.getString("recipeId"), ReportRepositoryImpl.map(doc),
                                doc.contains("reporterName") ? doc.getString("reporterName") : doc.getString("reporterId"),
                                doc.getString("description"),
                                doc.getString("targetId"), doc.getString("targetOwnerId"),
                                doc.getString("commentId"), doc.getDate("resolvedAt"),
                                Boolean.TRUE.equals(doc.getBoolean("removed"))));
                    }
                    rows.sort(Comparator.comparing((ReportReview r) -> r.resolved == null
                            ? r.report.created : r.resolved, Comparator.nullsLast(Comparator.reverseOrder())));
                    callback.complete(rows, null);
                })::remove;
    }

    private DocumentReference source(ReportReview r) {
        switch (r.report.type) {
            case PROFILE_PHOTO: return db.collection("avatars").document(r.owner);
            case COMMENT:
            case COMMENT_PHOTO:
                return db.collection("recipes").document(r.recipeId)
                        .collection("comments").document(r.comment);
            default: return db.collection("moderation").document(r.key);
        }
    }

    private Content content(ReportReview r, DocumentSnapshot doc) {
        switch (r.report.type) {
            case RECIPE:
            case RECIPE_PHOTO:
                return new Content(!doc.exists(), null, r.report.preview);
            case PROFILE_PHOTO:
                Blob avatar = doc.getBlob("photo");
                if (avatar != null && r.matchesPhoto(avatar.toBytes()))
                    return new Content(true, avatar.toBytes(), r.report.preview);
                break;
            case COMMENT:
                if (r.owner.equals(doc.getString("uid")) && r.report.preview.equals(doc.getString("text")))
                    return new Content(true, null, doc.getString("author"));
                break;
            case COMMENT_PHOTO:
                if (!r.owner.equals(doc.getString("uid")) || !(doc.get("photos") instanceof List)) break;
                for (Object value : (List<?>) doc.get("photos")) {
                    if (!(value instanceof Blob)) continue;
                    byte[] bytes = ((Blob) value).toBytes();
                    if (r.matchesPhoto(bytes)) return new Content(true, bytes, doc.getString("text"));
                }
                break;
        }
        return new Content(false, null, null);
    }

    @Override public void inspect(ReportReview r, Callback<Content> callback) {
        FirebaseResult.deliver(source(r).get(Source.SERVER).continueWith(task ->
                content(r, task.getResult())), callback);
    }

    @Override public void decide(ReportReview r, String rejection, boolean remove, Callback<Result> callback) {
        String uid = auth.getUid();
        if (uid == null || (rejection != null && (remove || !ReportReview.validRejection(rejection)))) {
            callback.complete(null, Callback.Failure.DENIED);
            return;
        }
        DocumentReference report = db.collection("reports").document(r.report.id);
        FirebaseResult.deliver(db.runTransaction(tx -> {
            DocumentSnapshot current = tx.get(report);
            if (!"NEW".equals(current.getString("status")) || !r.key.equals(current.getString("targetId")))
                return Result.CLOSED;
            if (remove) {
                DocumentReference ref = source(r);
                Content checked = content(r, tx.get(ref));
                if (!checked.available) return Result.CHANGED;
                if (r.report.type == Report.Type.RECIPE_PHOTO
                        && tx.get(db.collection("moderation").document("recipe-" + r.recipeId)).exists())
                    return Result.CHANGED;
                switch (r.report.type) {
                    case COMMENT:
                        tx.delete(ref);
                        break;
                    case COMMENT_PHOTO:
                        tx.update(ref, "photos", FieldValue.arrayRemove(Blob.fromBytes(checked.photo)));
                        break;
                    case PROFILE_PHOTO:
                        tx.delete(ref);
                        tx.update(db.collection("profiles").document(r.owner), "photo", FieldValue.delete());
                        break;
                    default:
                        // Bundled content is hidden by the marker below.
                        break;
                }
                tx.set(db.collection("moderation").document(r.removalKey()),
                        Collections.singletonMap("reportId", report.getId()));
            }
            Map<String, Object> changes = new HashMap<>();
            changes.put("status", rejection == null ? "ACCEPTED" : "REJECTED");
            changes.put("resolvedAt", FieldValue.serverTimestamp());
            changes.put("resolvedBy", uid);
            changes.put("removed", remove);
            if (rejection != null) changes.put("rejectionReason", rejection.trim());
            tx.update(report, changes);
            return Result.SAVED;
        }), callback);
    }
}
