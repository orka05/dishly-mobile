package com.dishly.domain.model;

import java.util.Date;
import java.util.Locale;

public final class CategoryRequest extends Suggestion {
    public enum Status {
        PENDING, ACCEPTED, REJECTED, RECATEGORIZED;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    public final String ingredientId;
    public final String requesterId;
    public final String author;
    public final Date createdAt;
    public final Status status;
    public final String itemId;
    public final String categoryName;
    public final Date decidedAt;

    public CategoryRequest(String id, String name, String detail, String ingredientId,
                           String requesterId, String author, Date createdAt, Status status,
                           String itemId, String categoryName, Date decidedAt) {
        super(id, CatalogItem.Group.INGREDIENT, name, detail);
        this.ingredientId = ingredientId;
        this.requesterId = requesterId;
        this.author = author;
        this.createdAt = createdAt;
        this.status = status;
        this.itemId = itemId;
        this.categoryName = categoryName;
        this.decidedAt = decidedAt;
    }

    public boolean matches(String query, String ingredient) {
        String term = CatalogItem.normalize(query).toLowerCase(Locale.ROOT);
        return name.toLowerCase(Locale.ROOT).contains(term)
                || ingredient.toLowerCase(Locale.ROOT).contains(term)
                || author.toLowerCase(Locale.ROOT).contains(term);
    }

    public boolean isDuplicate(String ingredient, String proposed) {
        return status == Status.PENDING && ingredientId.equals(ingredient)
                && CatalogItem.key(group, name).equals(CatalogItem.key(group, proposed));
    }

    public boolean notifyUser(String uid, boolean admin) {
        return status == Status.PENDING ? admin : requesterId.equals(uid);
    }
}
