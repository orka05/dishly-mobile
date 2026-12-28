package com.dishly.domain.model;

import java.util.Date;

public final class ReportReview {
    public final Report report;
    public final String recipeId, reporter, description, key, owner, comment;
    public final Date resolved;
    public final boolean removed;

    public ReportReview(Report report, String reporter, String description, String key,
                        String owner, String comment, Date resolved, boolean removed) {
        this(Report.Target.RECIPE_ID, report, reporter, description, key, owner, comment, resolved, removed);
    }

    public ReportReview(String recipeId, Report report, String reporter, String description, String key,
                        String owner, String comment, Date resolved, boolean removed) {
        this.recipeId = recipeId;
        this.report = report;
        this.reporter = reporter;
        this.description = description;
        this.key = key;
        this.owner = owner;
        this.comment = comment;
        this.resolved = resolved;
        this.removed = removed;
    }

    public String removalKey() {
        if (report.type == Report.Type.PROFILE_PHOTO) return "avatar-" + owner;
        if (!comment.isEmpty()) return "comment-" + Report.Target.discussionKey(recipeId, comment);
        return key;
    }

    public boolean matchesPhoto(byte[] photo) {
        return photo != null && new Report.Target(recipeId, report.type, owner, comment, "", photo).key().equals(key);
    }

    public static boolean validRejection(String reason) {
        return reason != null && !reason.trim().isEmpty() && reason.length() <= 500;
    }

    public static final class Content {
        public final boolean available;
        public final byte[] photo;
        public final String text;

        public Content(boolean available, byte[] photo, String text) {
            this.available = available;
            this.photo = photo;
            this.text = text;
        }
    }
}
