package com.dishly.domain.model;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

public final class Report {
    public enum Status { NEW, ACCEPTED, REJECTED, WITHDRAWN }

    public enum Reason {
        MISLEADING, DANGEROUS, DUPLICATE, SPAM, INAPPROPRIATE, OFFENSIVE,
        HARASSMENT, HATE, UNRELATED, COPYRIGHT, OTHER;

        public boolean validDetails(String details) {
            return details.length() <= 500 && (this != OTHER || !details.trim().isEmpty());
        }
    }

    public enum Type {
        RECIPE, RECIPE_PHOTO, COMMENT, COMMENT_PHOTO, PROFILE_PHOTO;

        public Reason[] reasons() {
            switch (this) {
                case RECIPE:
                    return new Reason[]{Reason.MISLEADING, Reason.DANGEROUS, Reason.DUPLICATE,
                            Reason.SPAM, Reason.INAPPROPRIATE, Reason.OTHER};
                case COMMENT:
                    return new Reason[]{Reason.SPAM, Reason.OFFENSIVE, Reason.HARASSMENT,
                            Reason.HATE, Reason.INAPPROPRIATE, Reason.OTHER};
                default:
                    return new Reason[]{Reason.INAPPROPRIATE, Reason.UNRELATED, Reason.COPYRIGHT,
                            Reason.SPAM, Reason.OTHER};
            }
        }
    }

    public static final class Target {
        public static final String RECIPE_ID = "lemon-chicken-orzo";
        public static final String TITLE = "Lemon Chicken & Orzo";
        public final Type type;
        public final String recipeId, owner, comment, preview;
        public final byte[] photo;

        public Target(Type type, String owner, String comment, String preview, byte[] photo) {
            this(RECIPE_ID, type, owner, comment, preview, photo);
        }

        public Target(String recipeId, Type type, String owner, String comment, String preview, byte[] photo) {
            this.recipeId = recipeId;
            this.type = type;
            this.owner = owner;
            this.comment = comment;
            this.preview = preview;
            this.photo = photo;
        }

        // Preserve existing IDs for reports submitted before the multi-recipe feed.
        public static String discussionKey(String recipeId, String comment) {
            return RECIPE_ID.equals(recipeId) ? comment : recipeId + ":" + comment;
        }

        public String key() {
            switch (type) {
                case RECIPE: return "recipe-" + recipeId;
                case RECIPE_PHOTO: return "cover-" + recipeId + "-v1";
                case COMMENT: return "comment-" + discussionKey(recipeId, comment);
                case COMMENT_PHOTO: return "attachment-" + discussionKey(recipeId, comment) + "-" + fingerprint(photo);
                case PROFILE_PHOTO: return "avatar-" + owner + "-" + fingerprint(photo);
                default: throw new IllegalStateException();
            }
        }

        private static String fingerprint(byte[] bytes) {
            try {
                StringBuilder result = new StringBuilder();
                for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) {
                    result.append(Character.forDigit((b >> 4) & 15, 16));
                    result.append(Character.forDigit(b & 15, 16));
                }
                return result.toString();
            } catch (NoSuchAlgorithmException impossible) {
                throw new AssertionError(impossible);
            }
        }
    }

    public final String id, preview, rejection;
    public final Type type;
    public final Reason reason;
    public final Status status;
    public final Date created;

    public Report(String id, String preview, Type type, Reason reason, Status status,
                  Date created, String rejection) {
        this.id = id;
        this.preview = preview;
        this.type = type;
        this.reason = reason;
        this.status = status;
        this.created = created;
        this.rejection = rejection;
    }

    public boolean canWithdraw() { return status == Status.NEW; }
    public boolean decided() { return status == Status.ACCEPTED || status == Status.REJECTED; }
}
